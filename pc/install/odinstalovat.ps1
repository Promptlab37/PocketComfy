<#
Odinstalace PocketComfy Serveru.

  powershell -ExecutionPolicy Bypass -File install\odinstalovat.ps1 -Root D:\PocketComfy [-Nasucho] [-SmazatSlozku] [-NechatModely]

Co udělá:
  1. odebere automatické spouštění (naplánovanou úlohu „PocketComfy Server“ a tailscale serve) a zastaví běžící server
  2. režim s EXISTUJÍCÍM ComfyUI: z jeho custom_nodes smaže JEN balíky uzlů, které tam přidal náš instalátor
     (seznam je v <Root>\instalace.json), a naši složku .pocketcomfy ve složce modelů (fronta stahování).
     Tvoje ComfyUI, jeho Python, balíčky, ostatní uzly ani stažené modely se nemažou.
  3. s -SmazatSlozku smaže celou složku -Root (program, jádro, JRE, Higgs; v režimu s vlastním ComfyUI i ComfyUI
     a MODELY v <Root>\models — s -NechatModely zůstane <Root>\models). Bez -SmazatSlozku jen vypíše, co smazat ručně.
  -Nasucho  nic nemaže, jen vypíše, co by udělal.
Co po odinstalaci v cizím ComfyUI zůstane: balíčky Pythonu, které si přidané uzly doinstalovaly (verze stávajících se
neměnily), a případné záplaty v balících, které jsi měl už předtím (původní soubory mají příponu .puvodni).
#>
param(
    [Parameter(Mandatory = $true)][string]$Root,
    [switch]$Nasucho,
    [switch]$SmazatSlozku,
    [switch]$NechatModely
)
$ErrorActionPreference = "Stop"
$Repo = Split-Path -Parent $PSScriptRoot
$Root = [IO.Path]::GetFullPath($Root).TrimEnd('\')
$StavCesta = Join-Path $Root "instalace.json"
function Info($t) { Write-Host $t }
function Akce($t) { Write-Host "  $(if ($Nasucho) { '[plán] ' } else { '' })$t" }

if ($Root -match '^[A-Za-z]:$' -or $Root.Length -lt 6) { throw "-Root '$Root' vypadá jako kořen disku — odmítám." }
if (-not (Test-Path $Root)) { throw "Složka $Root neexistuje." }
$Stav = $null
if (Test-Path $StavCesta) { $Stav = Get-Content $StavCesta -Raw -Encoding UTF8 | ConvertFrom-Json }
if (-not $Stav) {
    if (-not ((Test-Path (Join-Path $Root "jadro")) -or (Test-Path (Join-Path $Root "env")) -or (Test-Path (Join-Path $Root "server")))) {
        throw "$Root nevypadá jako instalace PocketComfy Serveru (chybí instalace.json i složky jadro/env/server) — nic nemažu."
    }
    Info "instalace.json chybí (starší instalace) — beru ji jako režim s vlastním ComfyUI."
}
$existujici = ($Stav -and $Stav.rezim -eq "existujici")
Info "Odinstalace PocketComfy Serveru z $Root — režim: $(if ($existujici) { "existující ComfyUI $($Stav.comfyui_dir)" } else { 'vlastní ComfyUI' })$(if ($Nasucho) { ' — SUCHÝ BĚH' })"

$port = 8197
$cfgCesta = Join-Path $Repo "launcher\config.json"
if (Test-Path $cfgCesta) { try { $c = Get-Content $cfgCesta -Raw -Encoding UTF8 | ConvertFrom-Json; if ($c.porty -and $c.porty.server) { $port = [int]$c.porty.server } } catch {} }
if (Test-Path (Join-Path $Root "pocketcomfy_server.vbs")) {
    Akce "odebrat naplánovanou úlohu 'PocketComfy Server' a tailscale serve pro port $port"
    Akce "zastavit server na http://127.0.0.1:$port (POST /vypnout) — ukončí i ComfyUI, které sám spustil"
    if (-not $Nasucho) {
        try { & (Join-Path $PSScriptRoot "autostart.ps1") -Root $Root -Odebrat -Tailscale } catch { Info "  autostart: $_" }
        try { $null = Invoke-RestMethod -Method Post "http://127.0.0.1:$port/vypnout" -TimeoutSec 5; Start-Sleep 5 } catch { Info "  server neběží (nebo neodpověděl) — pokračuji" }
    }
} else {
    Info "Automatické spouštění z této složky nastavené není — úlohu ani běžící server neruším."
    Info "Jestli server z této složky právě běží, zastav ho před mazáním (příkaz je v $Root\instalace-souhrn.txt)."
}

if ($existujici) {
    $cn = Join-Path $Stav.comfyui_dir "custom_nodes"
    $pridane = @(); if ($Stav.pridane_uzly) { $pridane = @($Stav.pridane_uzly) }
    Info "Uzly, které do $cn přidal instalátor ($($pridane.Count)):"
    foreach ($n in $pridane) {
        if ($n -notmatch '^[A-Za-z0-9_.\-]+$' -or $n -match '^\.+$') { Info "  podezřelé jméno '$n' — přeskakuji"; continue }
        $slozka = Join-Path $cn $n
        if (-not (Test-Path $slozka)) { Info "  $n — už tam není"; continue }
        Akce "smazat $slozka"
        if (-not $Nasucho) { Remove-Item -Recurse -Force $slozka }
    }
    if ($Stav.models_dir) {
        $stavova = Join-Path $Stav.models_dir ".pocketcomfy"
        if (Test-Path $stavova) { Akce "smazat $stavova (fronta stahování; modely zůstávají)"; if (-not $Nasucho) { Remove-Item -Recurse -Force $stavova } }
        Info "Modely stažené do $($Stav.models_dir) NEMAŽU — jsou ve tvém ComfyUI a může je používat."
    }
    Info "Tvoje ComfyUI ($($Stav.comfyui_dir)), jeho Python a ostatní uzly zůstávají beze změny."
}

$modely = Join-Path $Root "models"
if ($SmazatSlozku) {
    if (-not $existujici -and (Test-Path $modely) -and -not $NechatModely) { Info "POZOR: se složkou se smažou i modely v $modely (zachováš je parametrem -NechatModely)." }
    Set-Location ([IO.Path]::GetPathRoot($Root))
    foreach ($p in Get-ChildItem -LiteralPath $Root -Force) {
        if ($NechatModely -and $p.Name -eq "models") { Info "  nechávám $($p.FullName)"; continue }
        Akce "smazat $($p.FullName)"
        if (-not $Nasucho) { try { Remove-Item -LiteralPath $p.FullName -Recurse -Force } catch { Info "    nejde smazat ($_) — smaž ručně po zavření programů, které ji používají" } }
    }
    if (-not $Nasucho -and -not @(Get-ChildItem -LiteralPath $Root -Force).Count) { Remove-Item -LiteralPath $Root -Force }
    Info $(if ($Nasucho) { "Suchý běh: nic jsem nesmazal." } else { "Hotovo. Do systému instalátor nic jiného nezapsal." })
} else {
    Info "Složku $Root jsem nemazal. Smaž ji ručně, nebo spusť znovu s -SmazatSlozku$(if (-not $existujici) { ' (pozor: obsahuje i ComfyUI a modely; -NechatModely je zachová)' })."
}
