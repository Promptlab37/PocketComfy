<#
Autostart serveru PocketComfy: naplánovaná úloha při přihlášení uživatele, která spustí launcher\pocketcomfy_server.py
skrytě (wscript + .vbs — `-WindowStyle Hidden` okno neskryje, když je výchozí terminál Windows Terminal), a volitelně
vystaví port serveru do tailnetu přes `tailscale serve` (appka chodí na port serveru; starší appky na kompatibilní 8190/8191 — ty drží týž proces).

  powershell -ExecutionPolicy Bypass -File install\autostart.ps1 -Root D:\PocketComfy [-Config <launcher\config.json>]
      [-Nazev "PocketComfy Server"] [-ZpozdeniS 30] [-Spustit] [-Tailscale] [-Odebrat]

  -Spustit   po registraci úlohu rovnou spustí a počká na /status
  -Tailscale `tailscale serve --bg --tcp=<port> tcp://127.0.0.1:<port>` (jen tailnet, bez HTTPS certifikátu — appka chodí přímo na port)
  -Odebrat   odstraní JEN úlohu s tímto názvem (a s -Tailscale i serve pro ten port); nic jiného se nedotkne

Úloha: uživatel, který skript spustil (Limited, Interactive), spouštěč po přihlášení se zpožděním, jedna instance
(IgnoreNew), bez časového limitu, bez zastavení na baterii. Server sám hlídá a restartuje ComfyUI/jádro/Higgs,
úloha proto nic nerestartuje — jen ho při pádu znovu spustí (RestartCount 3 po minutě).
#>
param(
    [string]$Root = "D:\PocketComfy",
    [string]$Config = "",
    [string]$Nazev = "PocketComfy Server",
    [int]$ZpozdeniS = 30,
    [switch]$Spustit,
    [switch]$Tailscale,
    [switch]$Odebrat
)
$ErrorActionPreference = "Stop"
$Repo = Split-Path -Parent $PSScriptRoot
if (-not $Config) { $Config = Join-Path $Repo "launcher\config.json" }
$Vbs = Join-Path $Root "pocketcomfy_server.vbs"

function Port {
    $cfg = Get-Content $Config -Raw -Encoding UTF8 | ConvertFrom-Json
    $p = 8197; if ($cfg.porty -and $cfg.porty.server) { $p = [int]$cfg.porty.server }
    return $p
}
function PortyTailnet {
    $cfg = Get-Content $Config -Raw -Encoding UTF8 | ConvertFrom-Json
    $v = @(Port)
    if ($cfg.kompatibilni_porty -ne $false) {
        foreach ($k in @("comfyui_launcher", "higgs_launcher")) {
            $p = $(if ($cfg.porty -and $cfg.porty.$k) { [int]$cfg.porty.$k } elseif ($k -eq "comfyui_launcher") { 8190 } else { 8191 })
            if ($v -notcontains $p) { $v += $p }
        }
    }
    return $v
}
function TailscaleExe {
    foreach ($c in @("C:\Program Files\Tailscale\tailscale.exe", "$env:LOCALAPPDATA\Tailscale\tailscale.exe")) { if (Test-Path $c) { return $c } }
    return $null
}

function Tise($exe, [string[]]$argv) {
    $ErrorActionPreference = "Continue"
    $null = & $exe @argv 2>&1
    return $LASTEXITCODE
}

if ($Odebrat) {
    if ((Tise "schtasks.exe" @("/Query", "/TN", $Nazev)) -eq 0) {
        if ((Tise "schtasks.exe" @("/Delete", "/TN", $Nazev, "/F")) -eq 0) { Write-Host "úloha '$Nazev' odebrána" } else { Write-Host "úlohu '$Nazev' se nepodařilo odebrat" }
    } else { Write-Host "úloha '$Nazev' není" }
    foreach ($s in @($Vbs, (Join-Path $Root "pocketcomfy_server.task.xml"))) { if (Test-Path $s) { Remove-Item $s -Force } }
    if ($Tailscale -and (Test-Path $Config)) { $ts = TailscaleExe; if ($ts) { foreach ($port in (PortyTailnet)) { if ((Tise $ts @("serve", "--tcp=$port", "off")) -eq 0) { Write-Host "tailscale serve pro $port vypnut" } else { Write-Host "tailscale serve pro $port nebyl zapnutý" } } } }
    exit 0
}

if (-not (Test-Path $Config)) { throw "Config $Config není — spusť nejdřív install.ps1" }
$cfg = Get-Content $Config -Raw -Encoding UTF8 | ConvertFrom-Json
$Py = $cfg.python
if (-not $Py -or -not (Test-Path $Py)) { throw "config.json nemá platnou cestu python ($Py)" }
$Skript = Join-Path $Repo "launcher\pocketcomfy_server.py"
$port = Port

$cmd = "`"$Py`" `"$Skript`" --config `"$Config`""
$vbsText = @"
' Spusti server PocketComfy skryte (bez okna). Pouziva naplanovana uloha "$Nazev".
' Logy: viz config `logy` (server.log, comfyui.log, core.log, higgs_studio.log).
Set sh = CreateObject("WScript.Shell")
sh.Run "$($cmd.Replace('"', '""'))", 0, False
"@
[IO.File]::WriteAllText($Vbs, $vbsText, (New-Object Text.UTF8Encoding($false)))

$uzivatel = "$env:USERDOMAIN\$env:USERNAME"
$xml = @"
<?xml version="1.0" encoding="UTF-16"?>
<Task version="1.4" xmlns="http://schemas.microsoft.com/windows/2004/02/mit/task">
  <RegistrationInfo>
    <Description>PocketComfy Server (ComfyUI + jádro + web + Higgs) na portu $port; skrytě přes $Vbs</Description>
  </RegistrationInfo>
  <Triggers>
    <LogonTrigger>
      <Enabled>true</Enabled>
      <UserId>$uzivatel</UserId>
      <Delay>PT$($ZpozdeniS)S</Delay>
    </LogonTrigger>
  </Triggers>
  <Principals>
    <Principal id="Author">
      <UserId>$uzivatel</UserId>
      <LogonType>InteractiveToken</LogonType>
      <RunLevel>LeastPrivilege</RunLevel>
    </Principal>
  </Principals>
  <Settings>
    <MultipleInstancesPolicy>IgnoreNew</MultipleInstancesPolicy>
    <DisallowStartIfOnBatteries>false</DisallowStartIfOnBatteries>
    <StopIfGoingOnBatteries>false</StopIfGoingOnBatteries>
    <AllowHardTerminate>true</AllowHardTerminate>
    <StartWhenAvailable>true</StartWhenAvailable>
    <RunOnlyIfNetworkAvailable>false</RunOnlyIfNetworkAvailable>
    <AllowStartOnDemand>true</AllowStartOnDemand>
    <Enabled>true</Enabled>
    <Hidden>false</Hidden>
    <RunOnlyIfIdle>false</RunOnlyIfIdle>
    <WakeToRun>false</WakeToRun>
    <ExecutionTimeLimit>PT0S</ExecutionTimeLimit>
    <Priority>7</Priority>
    <RestartOnFailure>
      <Interval>PT1M</Interval>
      <Count>3</Count>
    </RestartOnFailure>
  </Settings>
  <Actions Context="Author">
    <Exec>
      <Command>wscript.exe</Command>
      <Arguments>"$Vbs"</Arguments>
    </Exec>
  </Actions>
</Task>
"@
$xmlCesta = Join-Path $Root "pocketcomfy_server.task.xml"
[IO.File]::WriteAllText($xmlCesta, $xml, [Text.Encoding]::Unicode)
& schtasks.exe /Create /TN $Nazev /XML $xmlCesta /F | Out-Null
if ($LASTEXITCODE -ne 0) { throw "schtasks /Create selhal (kód $LASTEXITCODE)" }
Write-Host "úloha „$Nazev“: při přihlášení $uzivatel po $ZpozdeniS s → wscript $Vbs → $cmd"

if ($Tailscale) {
    $ts = TailscaleExe
    if (-not $ts) { Write-Host "Tailscale není nainstalovaný — serve přeskočen" }
    else {
        foreach ($tp in (PortyTailnet)) {
            & $ts serve --bg --tcp=$tp "tcp://127.0.0.1:$tp"
            Write-Host "tailscale serve: tcp $tp → 127.0.0.1:$tp (jen tailnet); stav: tailscale serve status"
        }
    }
}

if ($Spustit) {
    & schtasks.exe /Run /TN $Nazev | Out-Null
    $ok = $false
    foreach ($i in 1..40) { Start-Sleep 2; try { $s = Invoke-RestMethod "http://127.0.0.1:$port/status" -TimeoutSec 3; $ok = $true; break } catch {} }
    if ($ok) {
        $sl = @()
        foreach ($pr in $s.sluzby.PSObject.Properties) { $sl += ('{0}={1}' -f $pr.Name, $(if ($pr.Value.bezi) { 'běží' } else { 'ne' })) }
        Write-Host ("server běží: pocketcomfy {0}, jádro {1}, služby: {2}" -f $s.verze_serveru, $s.verze, ($sl -join ', '))
    } else { Write-Host "server do 80 s neodpověděl na http://127.0.0.1:$port/status — viz logy (config: logy)"; exit 1 }
}
