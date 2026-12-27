<#
PocketComfy Server – instalátor.

DVA REŽIMY
  A) bez ComfyUI (výchozí) – instalátor postaví vlastní prostředí i ComfyUI:
       powershell -ExecutionPolicy Bypass -File install\install.ps1 -Root D:\PocketComfy
  B) s ComfyUI, které už na počítači je – použije se tvoje ComfyUI, jeho Python a jeho složka modelů:
       powershell -ExecutionPolicy Bypass -File install\install.ps1 -Root D:\PocketComfy -ExistujiciComfy D:\ComfyUI
           [-Python <python.exe té instalace>] [-ComfyAdresa http://127.0.0.1:8188] [-NespoustetComfy]
     V režimu B se NEINSTALUJE ComfyUI, Python ani torch a v cizím prostředí se NEMĚNÍ verze balíčků
     (pip jede se zámkem z `pip freeze` toho prostředí; vypíná ho jen výslovné -PovolitZmenyBalicku).
     Přidají se jen balíky uzlů, které v custom_nodes chybí; existující se nepřepisují ani nepřepínají na jiný commit.
     Seznam toho, co instalátor do cizího ComfyUI přidal, je v <Root>\instalace.json (čte ho odinstalovat.ps1).

  -Nasucho = suchý běh pro oba režimy: nic nestahuje, neinstaluje ani nezapisuje, jen vypíše plán
             (co by nainstaloval, kam, kolik GB). V cizím ComfyUI spustí jen čtení (python -c "import torch…", git rev-parse).

Kroky režimu A (každý se přeskočí, když už je hotový; pip jede s PIP_CONFIG_FILE=nul, tj. bez pip.ini):
  1. venv s Pythonem 3.12 v <Root>\env (-PythonExe = konkrétní python.exe, jinak `py -3.12`)
  2. torch/torchvision/torchaudio z manifest\python.json, pak manifest\requirements-lock.txt
  3. ComfyUI z manifest\comfyui.json na daný commit do <Root>\ComfyUI (klon, ne balení – GPL-3)
  4. balíky uzlů z manifest\custom_nodes.json (cizí: git na commit; naše: server\custom_nodes tohoto repozitáře),
     jejich requirements.txt se zámkem verzí (pip "bez" = nic, "seedvc" = zvláštní postup z README záplaty)
  5. záplaty jako skripty ze server\patches (Turbo LoRA, PixelDriftFix, Latent-Continuation, soubory Seed-VC)
     + kontrola, že torch zůstal na připnuté verzi s CUDA
  6. složka modelů (-ModelsDir nebo <Root>\models) a extra_model_paths.yaml;
     s -Modely ted stáhne modely vybraných karet hned (install\stahni_modely.py), s -Modely overit jen ověří odkazy
  7. launcher\config.json
  8. JRE (Temurin 21, připnuté vydání + SHA-256) do <Root>\jre
  9. artefakty (JAR jádra, zdroje, web) z vydání na GitHubu podle manifest\artefakty.json do <Root>\jadro
 10. config.json doplnit o java, core_jar, zdroje, web_dist, porty
 11. spustit server a otevřít stránku Modely (výběr karet, stahování na pozadí)
 12. Higgs Audio Studio (hlasy) do <Root>\higgs s vlastním venv
Režim B: místo kroků 1–3 kontrola cizího Pythonu a verze ComfyUI (E1; starší než manifest\comfyui.json = varování),
krok 4 jen chybějící uzly (E2), krok 5 záplaty jen u balíků, které přidal instalátor nebo jsou na zkoušeném commitu (E3),
krok 6 bez zápisu do cizího ComfyUI (E4, respektuje jeho extra_model_paths.yaml); kroky 7–12 stejné.
Git: systémový, jinak <Root>\tools\git (MinGit), jinak ho instalátor stáhne (připnutá verze + SHA-256).
Python 3.12 pro venv: -PythonExe, py -3.12, python3.12, python, jinak uv (<Root>\tools\uv) → <Root>\tools\python.
Před instalací se počítá místo na disku (program + modely karet z -Karty) a při nedostatku se instalace zastaví.
Na konci se vypíše souhrn (a uloží do <Root>\instalace-souhrn.txt). Log: <Root>\install.log.
-JenJadro = jen kroky 8–10, -JenModely = jen 6, 7 a 11, -JenHiggs = jen 12.
#>
param(
    [string]$Root = "D:\PocketComfy",
    [string]$ModelsDir = "",
    [string]$PythonExe = "",
    [int]$Port = 8188,
    [int]$ServerPort = 8197,
    [int]$CorePort = 8195,
    [string]$JreUrl = "https://github.com/adoptium/temurin21-binaries/releases/download/jdk-21.0.13%2B9/OpenJDK21U-jre_x64_windows_hotspot_21.0.13_9.zip",
    [string]$JreSha256 = "2332c0b4cff6bed722da3567c91d5e47568bcba863fa4945d0a8d6fc76158628",
    [string]$HfToken = "",
    [string]$CivitaiToken = "",
    [switch]$BezPip,
    [switch]$BezUzlu,
    [switch]$JenJadro,
    [switch]$JenModely,
    [switch]$BezProhlizece,
    [switch]$JenHiggs,
    [switch]$BezHiggs,
    [string]$ArtefaktyZip = "",
    [string]$ExistujiciComfy = "",
    [string]$Python = "",
    [string]$ComfyAdresa = "",
    [switch]$NespoustetComfy,
    [string]$ComfyParametry = "",
    [switch]$PovolitZmenyBalicku,
    [switch]$Nasucho,
    [string]$Karty = "",
    [switch]$BezKontrolyMista,
    [ValidateSet("web", "ted", "overit")][string]$Modely = "web",
    [switch]$ModelyVolitelne,
    [switch]$SouhlasLicence,
    [string]$ModelyZ = "",
    [string]$PipCacheZ = ""
)
$ErrorActionPreference = "Stop"
$env:PIP_CONFIG_FILE = "nul"
$env:PIP_DISABLE_PIP_VERSION_CHECK = "1"
$Repo = Split-Path -Parent $PSScriptRoot
$Koren = Split-Path -Parent $Repo
$Root = [IO.Path]::GetFullPath($Root).TrimEnd('\')
$Log = Join-Path $Root "install.log"
$UvUrl = "https://github.com/astral-sh/uv/releases/download/0.12.23/uv-x86_64-pc-windows-msvc.zip"
$UvSha = "75d05de6762778c31ee183398de7dd15093fad0ed90b1f236d8205ea5ec00c90"
$GitUrl = "https://github.com/git-for-windows/git/releases/download/v2.56.0.windows.1/MinGit-2.56.0-64-bit.zip"
$GitSha = "064b440ff870ed5198527e8f3a92cdf5bd2fd0fedf5e718af95e3fdaddeff718"
$Tools = Join-Path $Root "tools"
$StavCesta = Join-Path $Root "instalace.json"
$GbProgram = 15
$GbNase = 2
$GbUzel = 0.15
$GbHiggs = 8

$script:Hotovo = New-Object System.Collections.ArrayList
$script:Preskoceno = New-Object System.Collections.ArrayList
$script:Pozor = New-Object System.Collections.ArrayList
function Ok($t) { $null = $script:Hotovo.Add($t) }
function Vynechano($t) { $null = $script:Preskoceno.Add($t) }
function Varuj($t) { $null = $script:Pozor.Add($t); Zapis "POZOR: $t" }

if (-not $Nasucho) {
    New-Item -ItemType Directory -Force $Root | Out-Null
    $Tmp = Join-Path $Root "tmp"; New-Item -ItemType Directory -Force $Tmp | Out-Null
    $env:TMP = $Tmp; $env:TEMP = $Tmp; $env:PIP_CACHE_DIR = Join-Path $Root "pip-cache"
    if ($PipCacheZ) {
        $zdrojC = [IO.Path]::GetFullPath($PipCacheZ).TrimEnd('\'); $n = 0
        if (-not (Test-Path $zdrojC)) { throw "-PipCacheZ '$PipCacheZ' neexistuje." }
        foreach ($f in Get-ChildItem $zdrojC -Recurse -File -Force) {
            $c = Join-Path $env:PIP_CACHE_DIR $f.FullName.Substring($zdrojC.Length + 1)
            if (Test-Path $c) { continue }
            New-Item -ItemType Directory -Force (Split-Path -Parent $c) | Out-Null
            New-Item -ItemType HardLink -Path $c -Target $f.FullName | Out-Null; $n++
        }
        Write-Host "pip cache: $n pevných odkazů z $zdrojC"
    }
} else { $Tmp = Join-Path $Root "tmp" }
function Zapis($t) {
    $r = "{0:yyyy-MM-dd HH:mm:ss}  {1}" -f (Get-Date), $t
    if ($Nasucho) { Write-Host $t } else { Write-Host $r; Add-Content -Path $Log -Value $r -Encoding utf8 }
}
function Plan($t) { Write-Host "  [plán] $t" }
function StahniOvereny($url, $cil, $sha) {
    Zapis "stahuji $url"
    [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
    (New-Object Net.WebClient).DownloadFile($url, $cil)
    $h = (Get-FileHash $cil -Algorithm SHA256).Hash.ToLower()
    if ($h -ne $sha) { Remove-Item $cil -Force; throw "kontrolní součet nesedí ($url): $h" }
}
function NajdiGit {
    $g = Get-Command git -ErrorAction SilentlyContinue
    if ($g) { return $g.Source }
    $m = Join-Path $Tools "git\cmd\git.exe"
    if (Test-Path $m) { return $m }
    if ($Nasucho) { return $null }
    New-Item -ItemType Directory -Force $Tools, $Tmp | Out-Null
    $zip = Join-Path $Tmp "mingit.zip"
    StahniOvereny $GitUrl $zip $GitSha
    Expand-Archive $zip (Join-Path $Tools "git") -Force; Remove-Item $zip -Force
    if (-not (Test-Path $m)) { throw "MinGit: v archivu není cmd\git.exe" }
    Zapis "git: MinGit 2.56.0 do $(Join-Path $Tools 'git') (systémový PATH se nemění)"
    return $m
}
function Spust($exe, [string[]]$argv, $cwd = $null) {
    if ($Nasucho) { throw "vnitřní chyba: v suchém běhu se nic nespouští ($exe $($argv -join ' '))" }
    $p = Start-Process -FilePath $exe -ArgumentList $argv -PassThru -NoNewWindow -WorkingDirectory ($(if ($cwd) { $cwd } else { $Root }))
    $null = $p.Handle; $p.WaitForExit()
    return $p.ExitCode
}
function Gitx([string[]]$argv, $cwd = $null) {
    return (Spust $Git (@("-c", "filter.lfs.process=", "-c", "filter.lfs.smudge=", "-c", "filter.lfs.required=false") + $argv) $cwd)
}
function Spust2($exe, [string[]]$argv) {
    $p = Start-Process -FilePath $exe -ArgumentList $argv -PassThru -NoNewWindow -WorkingDirectory $PSScriptRoot
    $null = $p.Handle; $p.WaitForExit()
    return $p.ExitCode
}
function Program($exe, [string[]]$argv, $cwd = $null) {
    $psi = New-Object System.Diagnostics.ProcessStartInfo
    $psi.FileName = $exe
    $psi.Arguments = (@($argv | ForEach-Object { if ($_ -match '[\s"]') { '"' + ($_ -replace '"', '\"') + '"' } else { $_ } }) -join ' ')
    $psi.UseShellExecute = $false; $psi.RedirectStandardOutput = $true; $psi.RedirectStandardError = $true; $psi.CreateNoWindow = $true
    $psi.WorkingDirectory = $(if ($cwd) { $cwd } else { Join-Path $Repo "manifest" })
    try { $p = [System.Diagnostics.Process]::Start($psi) } catch { return @{ Kod = -1; Out = ""; Err = "$_" } }
    $errUloha = $p.StandardError.ReadToEndAsync()
    $out = $p.StandardOutput.ReadToEnd()
    $p.WaitForExit()
    return @{ Kod = $p.ExitCode; Out = ("" + $out).Trim(); Err = ("" + $errUloha.Result).Trim() }
}
function Vystup($exe, [string[]]$argv) {
    $v = Program $exe $argv
    if ($v.Kod -ne 0 -or -not $v.Out) { return $null }
    return $v.Out
}
function VystupErr($exe, [string[]]$argv) {
    $v = Program $exe $argv
    $t = ($v.Err + "`n" + $v.Out).Trim()
    if ($v.Kod -ne 0 -or -not $t) { return $null }
    return $t
}
function ZObjektu($o) {
    if ($o -is [System.Management.Automation.PSCustomObject]) {
        $h = [ordered]@{}; foreach ($pr in $o.PSObject.Properties) { $h[$pr.Name] = ZObjektu $pr.Value }; return $h
    }
    if ($o -is [array]) { return @($o | ForEach-Object { ZObjektu $_ }) }
    return $o
}
function VolnoGB($cesta) {
    $koren = [IO.Path]::GetPathRoot([IO.Path]::GetFullPath($cesta))
    if ($koren -notmatch '^[A-Za-z]:\\$') { return $null }
    return [math]::Round((New-Object IO.DriveInfo($koren)).AvailableFreeSpace / 1GB, 1)
}
function Disk($cesta) { return ([IO.Path]::GetPathRoot([IO.Path]::GetFullPath($cesta))).TrimEnd('\').ToUpper() }
function StejnyCommit($a, $b) {
    if (-not $a -or -not $b) { return $false }
    $a = $a.ToLower(); $b = $b.ToLower()
    return ($a.StartsWith($b) -or $b.StartsWith($a))
}
function HeadUzlu($slozka) {
    if (-not (Test-Path (Join-Path $slozka ".git"))) { return $null }
    if (-not $Git) { return $null }
    $v = Program $Git @("-C", $slozka, "rev-parse", "HEAD")
    if ($v.Kod -ne 0) { return $null }
    return $v.Out
}
function CtiExtraPaths($soubor) {
    $v = @(); $akt = $null
    foreach ($r in Get-Content $soubor -Encoding UTF8) {
        if ($r -match '^\s*#' -or -not $r.Trim()) { continue }
        if ($r -match '^([^\s:#][^:]*):\s*$') { $akt = @{ nazev = $Matches[1].Trim(); base = ""; vychozi = $false }; $v += $akt; continue }
        if ($akt -and $r -match '^\s+base_path:\s*(.+?)\s*$') { $akt.base = $Matches[1].Trim('"', "'") }
        if ($akt -and $r -match '^\s+is_default:\s*[Tt]rue') { $akt.vychozi = $true }
    }
    return @($v | Where-Object { $_.base })
}
function ZapisZamek($radky, $cil) {
    $z = @($radky | ForEach-Object { "$_".Trim() } | Where-Object { $_ -match '^[A-Za-z0-9_.\-]+==\S+$' })
    [IO.File]::WriteAllLines($cil, [string[]]$z, (New-Object Text.UTF8Encoding($false)))
    return $z.Count
}

$Stav = $null
if (Test-Path $StavCesta) { try { $Stav = Get-Content $StavCesta -Raw -Encoding UTF8 | ConvertFrom-Json } catch { $Stav = $null } }
if (-not $ExistujiciComfy -and $Stav -and $Stav.rezim -eq "existujici" -and $Stav.comfyui_dir) {
    $ExistujiciComfy = $Stav.comfyui_dir
    if (-not $Python -and $Stav.python) { $Python = $Stav.python }
    Zapis "instalace v $Root je v režimu existujícího ComfyUI ($ExistujiciComfy) — pokračuji v něm"
}
$Ex = [bool]$ExistujiciComfy
if ($Stav -and $Stav.rezim -eq "vlastni" -and $Ex) { throw "V $Root už je instalace s vlastním ComfyUI. Pro režim existujícího ComfyUI zvol jinou složku -Root." }
$Pridane = @(); if ($Stav -and $Stav.pridane_uzly) { $Pridane = @($Stav.pridane_uzly) }

$EnvDir = Join-Path $Root "env"; $EnvPy = Join-Path $EnvDir "Scripts\python.exe"
$ComfyDir = Join-Path $Root "ComfyUI"
$CfgCesta = Join-Path $Repo "launcher\config.json"
$SrvPy = $EnvPy
$ComfyEnvRoot = $EnvDir
$Sage = $true
$ExBezi = $false
if ($Ex) {
    if ($ComfyAdresa) {
        if ($ComfyAdresa -notmatch '^http://(127\.0\.0\.1|localhost)(:(\d+))?/?$') {
            throw "-ComfyAdresa '$ComfyAdresa' zatím nejde: server se umí připojit jen ke ComfyUI na tomto počítači (http://127.0.0.1:<port>)."
        }
        if ($Matches[3]) { $Port = [int]$Matches[3] } else { $Port = 80 }
    }
    $ComfyDir = [IO.Path]::GetFullPath($ExistujiciComfy).TrimEnd('\')
    if (-not (Test-Path (Join-Path $ComfyDir "main.py")) -and (Test-Path (Join-Path $ComfyDir "ComfyUI\main.py"))) { $ComfyDir = Join-Path $ComfyDir "ComfyUI" }
    if (-not (Test-Path (Join-Path $ComfyDir "main.py"))) { throw "V '$ExistujiciComfy' není ComfyUI (chybí main.py). Zadej složku, ve které main.py leží." }
    if ([IO.Path]::GetFullPath($Root).TrimEnd('\').ToLower().StartsWith($ComfyDir.ToLower())) { throw "-Root nesmí být uvnitř ComfyUI ($ComfyDir) — zvol vlastní složku, např. D:\PocketComfy." }
}
$rezimText = $(if ($Ex) { "existující ComfyUI $ComfyDir" } else { "vlastní ComfyUI" })
Zapis "== PocketComfy Server: instalace do $Root — $rezimText$(if ($Nasucho) { ' — SUCHÝ BĚH (nic se nestahuje ani nezapisuje)' })$(if ($JenJadro) { ' — jen kroky 8–10 (JRE, jádro, web)' })$(if ($JenModely) { ' — jen kroky 6, 7 a 11 (modely)' })"

function NajdiPython {
    if ($script:PythonExe) { return }
    foreach ($k in @("py -3.12", "python3.12", "python")) {
        $casti = $k -split ' '
        $dalsi = @(); if ($casti.Count -gt 1) { $dalsi = @($casti[1..($casti.Count - 1)]) }
        $v = Program $casti[0] ($dalsi + @("-c", "import sys;print(sys.version_info[:2])"))
        if ($v.Kod -eq 0 -and $v.Out -match "\(3, 12\)") { $script:PythonExe = $k; break }
    }
    if (-not $script:PythonExe) {
        $uv = Join-Path $Tools "uv\uv.exe"
        if (-not (Test-Path $uv)) {
            New-Item -ItemType Directory -Force $Tools | Out-Null
            $zip = Join-Path $Tmp "uv.zip"; StahniOvereny $UvUrl $zip $UvSha
            Expand-Archive $zip (Join-Path $Tools "uv") -Force; Remove-Item $zip -Force
        }
        $env:UV_PYTHON_INSTALL_DIR = Join-Path $Tools "python"; $env:UV_CACHE_DIR = Join-Path $Tmp "uv-cache"; $env:UV_NO_MODIFY_PATH = "1"
        $rc = Spust $uv @("python", "install", "3.12", "--quiet")
        if ($rc) { throw "uv python install 3.12 selhal (kód $rc) — zkontroluj připojení, nebo nainstaluj Python 3.12 z python.org a zadej -PythonExe." }
        $v = Program $uv @("python", "find", "3.12", "--no-project")
        $kand = ("" + ($v.Out -split "`r?`n" | Select-Object -First 1)).Trim()
        if ($v.Kod -ne 0 -or -not $kand -or -not (Test-Path $kand)) { throw "Python 3.12 od uv nenalezen." }
        $script:PythonExe = $kand
        Zapis "python 3.12 (uv): $kand"
    }
}
function VytvorVenv($cil) {
    NajdiPython
    Zapis "venv: $PythonExe -m venv $cil"
    if (Test-Path $PythonExe) { $rc = Spust $PythonExe @("-m", "venv", "`"$cil`"") }
    else {
        $casti = $PythonExe -split ' '
        $dalsi = @(); if ($casti.Count -gt 1) { $dalsi = @($casti[1..($casti.Count - 1)]) }
        $rc = Spust $casti[0] ($dalsi + @("-m", "venv", "`"$cil`""))
    }
    if (-not (Test-Path (Join-Path $cil "Scripts\python.exe"))) { throw "venv $cil se nevytvořil (kód $rc)" }
}

if ($JenHiggs) { $JenJadro = $true; $JenModely = $true }
$Plna = (-not $JenJadro -and -not $JenModely)
$Py = Get-Content (Join-Path $Repo "manifest\python.json") -Raw | ConvertFrom-Json
$Comfy = Get-Content (Join-Path $Repo "manifest\comfyui.json") -Raw | ConvertFrom-Json
$Uzly = Get-Content (Join-Path $Repo "manifest\custom_nodes.json") -Raw -Encoding UTF8 | ConvertFrom-Json
$Manifest = Get-Content (Join-Path $Repo "manifest\modely.json") -Raw -Encoding UTF8 | ConvertFrom-Json
$CN = Join-Path $ComfyDir "custom_nodes"
$Zaplaty = @(
    @{ balik = "ComfyUI-MiniMax-H3-Turbo"; skript = "ComfyUI-MiniMax-H3-Turbo\patch_turbo_lora.py"; soubor = "__init__.py" },
    @{ balik = "ComfyUI-PixelDriftFix"; skript = "ComfyUI-PixelDriftFix\patch_pixeldrift.py"; soubor = "pixel_drift_fix_node.py" },
    @{ balik = "Minimax-H3-Latent-Continuation"; skript = "Minimax-H3-Latent-Continuation\patch_refmods.py"; soubor = "nodes.py" },
    @{ balik = "ComfyUI_Seed-VC"; kopie = @(@("ComfyUI_Seed-VC\seedvcnode.py", "seedvcnode.py"), @("ComfyUI_Seed-VC\bigvgan.py", "seed_vc\modules\bigvgan\bigvgan.py")) }
)
$ZaplatovaneBaliky = @($Zaplaty | ForEach-Object { $_.balik })
$Git = NajdiGit
if ($Git) { Zapis "git: $Git" } else { Zapis "git: v systému není — instalace stáhne MinGit do $Tools\git" }
$SeedVcBalicky = @("librosa", "munch", "argbind", "pyloudnorm", "julius", "ffmpy", "pystoi", "torch-stoi", "flatten-dict", "markdown2", "randomname", "importlib_resources")

if ($Ex) {
    if ($Python) { if (-not (Test-Path $Python)) { throw "-Python '$Python' neexistuje." } }
    else {
        $rodic = Split-Path -Parent $ComfyDir
        foreach ($k in @((Join-Path $ComfyDir "python_embeded\python.exe"), (Join-Path $rodic "python_embeded\python.exe"),
                         (Join-Path $ComfyDir "venv\Scripts\python.exe"), (Join-Path $ComfyDir ".venv\Scripts\python.exe"),
                         (Join-Path $rodic "venv\Scripts\python.exe"), (Join-Path $rodic ".venv\Scripts\python.exe"))) {
            if (Test-Path $k) { $Python = $k; break }
        }
        if (-not $Python) {
            try {
                $spoj = Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction Stop | Select-Object -First 1
                $proc = Get-Process -Id $spoj.OwningProcess -ErrorAction Stop
                if ($proc.Path -and (Split-Path -Leaf $proc.Path) -match '^python(w)?\.exe$') { $Python = $proc.Path; Zapis "E1 Python odvozen z běžícího ComfyUI na portu ${Port}: $Python" }
            } catch {}
        }
        if (-not $Python) {
            throw ("Nenašel jsem Python tvého ComfyUI (hledal jsem python_embeded, venv a .venv v $ComfyDir a o složku výš). " +
                   "Spusť své ComfyUI a instalaci zopakuj (Python si pak zjistím sám), nebo ho zadej parametrem -Python <cesta k python.exe>. Kde ho zjistíš: v okně běžícího ComfyUI bývá na začátku řádek " +
                   "'Python executable' (ComfyUI Manager), u Condy je to <složka prostředí>\python.exe.")
        }
    }
    $SrvPy = $Python
    $kod = "import sys, importlib.util, torch, aiohttp; print(sys.version.split()[0], torch.__version__, torch.version.cuda, aiohttp.__version__, int(importlib.util.find_spec('sageattention') is not None))"
    $v = Program $Python @("-c", $kod)
    if ($v.Kod -ne 0 -or -not $v.Out) {
        $posl = ($v.Err -split "`n" | Select-Object -Last 1)
        throw "Python $Python neumí 'import torch, aiohttp' ($posl). Je to opravdu Python, kterým tvoje ComfyUI běží? Zadej správný parametrem -Python."
    }
    $c = ($v.Out -split "`n" | Select-Object -Last 1).Trim() -split '\s+'
    $ExPyVerze = $c[0]; $ExTorch = $c[1]; $ExCuda = $c[2]; $ExAiohttp = $c[3]; $Sage = ($c[4] -eq "1")
    Zapis "E1 Python tvého ComfyUI: $Python"
    Zapis "   Python $ExPyVerze, torch $ExTorch (CUDA $ExCuda), aiohttp $ExAiohttp, sageattention $(if ($Sage) { 'ano' } else { 'ne' })"
    if ($ExCuda -eq "None") { Varuj "torch v tvém ComfyUI je bez CUDA (verze pro procesor) — generování na grafice nepůjde, dokud si torch s CUDA nenainstaluješ sám." }
    if ($ExTorch -ne $Py.torch) { Varuj "tvoje ComfyUI má torch $ExTorch, server je zkoušený s $($Py.torch). Torch neměním; některé uzly nebo karty nemusí fungovat." }
    if (-not $ExPyVerze.StartsWith($Py.python)) { Varuj "tvoje ComfyUI běží na Pythonu $ExPyVerze, server je zkoušený s $($Py.python)." }
    if (-not $Sage) { Varuj "v tvém ComfyUI není sageattention — server ho bude spouštět bez --use-sage-attention (video karty poběží pomaleji)." }
    $ComfyEnvRoot = Split-Path -Parent $Python
    if ((Split-Path -Leaf $ComfyEnvRoot) -eq "Scripts") { $ComfyEnvRoot = Split-Path -Parent $ComfyEnvRoot }
    $ExVerzeComfy = ""
    try { $st = Invoke-RestMethod "http://127.0.0.1:$Port/system_stats" -TimeoutSec 3; $ExBezi = $true; $ExVerzeComfy = "" + $st.system.comfyui_version } catch {}
    if ($ExBezi) { Zapis "   ComfyUI teď běží na http://127.0.0.1:$Port (verze $ExVerzeComfy) — server se k němu připojí; nové uzly se načtou až po jeho restartu" }
    else { Zapis "   ComfyUI teď na http://127.0.0.1:$Port neběží — server ho bude spouštět sám ($Python main.py)" }
    if (-not $ExVerzeComfy) {
        $vf = Join-Path $ComfyDir "comfyui_version.py"
        if ((Test-Path $vf) -and ((Get-Content $vf -Raw) -match '__version__\s*=\s*"([^"]+)"')) { $ExVerzeComfy = $Matches[1] }
    }
    if (-not $ExVerzeComfy) { Varuj "verzi tvého ComfyUI neumím zjistit — server je zkoušený s $($Comfy.verze)." }
    else {
        Zapis "   verze tvého ComfyUI: $ExVerzeComfy (zkoušeno s $($Comfy.verze))"
        $starsi = $false
        try { $starsi = ([version]($ExVerzeComfy -replace '[^0-9.].*$', '')) -lt ([version]$Comfy.verze) } catch {}
        if ($starsi) { Varuj "tvoje ComfyUI $ExVerzeComfy je STARŠÍ než $($Comfy.verze), se kterou je server zkoušený — některé karty nemusí jít (chybějící uzly ComfyUI). Aktualizuj ho ve svém ComfyUI Manageru; instalátor verzi ComfyUI nemění." }
        elseif ($ExVerzeComfy -ne $Comfy.verze) { Zapis "   (novější než zkoušená — neměním nic)" }
    }
}

if (-not $ModelsDir) { $ModelsDir = $(if ($Ex) { Join-Path $ComfyDir "models" } else { Join-Path $Root "models" }) }
$DalsiModely = @()
if ($Ex) {
    $yamlCizi = Join-Path $ComfyDir "extra_model_paths.yaml"
    if (Test-Path $yamlCizi) {
        $sekce = @(CtiExtraPaths $yamlCizi)
        Zapis "E4 extra_model_paths.yaml tvého ComfyUI ($($sekce.Count) složek navíc) — soubor neměním:"
        foreach ($s in $sekce) { Zapis "     $($s.nazev): $($s.base)$(if ($s.vychozi) { '  (výchozí pro ukládání)' })"; $DalsiModely += $s.base }
    } else { Zapis "E4 extra_model_paths.yaml v tvém ComfyUI není" }
    $vlastniModels = (Join-Path $ComfyDir "models").ToLower()
    $znama = @($vlastniModels) + @($DalsiModely | ForEach-Object { [IO.Path]::GetFullPath($_).TrimEnd('\', '/').ToLower() })
    if ($znama -notcontains ([IO.Path]::GetFullPath($ModelsDir).TrimEnd('\', '/').ToLower())) {
        Varuj "složku modelů $ModelsDir tvoje ComfyUI nezná (není to jeho models ani base_path v extra_model_paths.yaml) — stažené modely neuvidí, dokud ji tam sám nepřidáš."
    }
    Zapis "   modely se budou stahovat do: $ModelsDir"
}
$vsechnyKarty = @($Manifest.karty.PSObject.Properties | ForEach-Object { $_.Name })
if ($Karty -eq "zadne") { $vybraneKarty = @() }
elseif ($Karty -eq "vse") { $vybraneKarty = $vsechnyKarty }
elseif ($Karty) {
    $vybraneKarty = @($Karty -split '[,;\s]+' | Where-Object { $_ })
    $nezname = @($vybraneKarty | Where-Object { $vsechnyKarty -notcontains $_ })
    if ($nezname.Count) { throw "-Karty: neznám '$($nezname -join ', ')'. Platná id: $($vsechnyKarty -join ', ')" }
} else { $vybraneKarty = @($Manifest.karty.PSObject.Properties | Where-Object { $_.Value.vychozi } | ForEach-Object { $_.Name }) }
$potrSoubory = @{}; $potrSluzby = @{}
foreach ($k in $vybraneKarty) {
    $karta = $Manifest.karty.$k
    foreach ($s in @($karta.soubory)) { if ($s -and $s.nutny) { $potrSoubory[$s.soubor] = $true } }
    foreach ($sl in @($karta.sluzby)) { if ($sl) { $potrSluzby[$sl] = $true } }
}
$bajtyModely = 0.0; $pocetChybi = 0; $pocetMam = 0; $soukromeChybi = @()
foreach ($jm in $potrSoubory.Keys) {
    $m = $Manifest.modely.$jm; if (-not $m) { continue }
    $rel = Join-Path ($m.slozka -replace '/', '\') $jm
    $mam = $false
    foreach ($zaklad in (@($ModelsDir) + $DalsiModely)) { if (Test-Path (Join-Path $zaklad $rel)) { $mam = $true; break } }
    if ($mam) { $pocetMam++; continue }
    if ($m.soukromy) { $soukromeChybi += $jm; continue }
    $pocetChybi++
    if ($Modely -ne "overit" -and -not $ModelyZ) { $bajtyModely += [double]$m.velikost }
}
$bajtySluzby = 0.0
foreach ($sl in $potrSluzby.Keys) {
    if ($sl -eq "higgs" -and $BezHiggs) { continue }
    $s = $Manifest.sluzby.$sl; if (-not $s) { continue }
    $cilSl = Join-Path $Root ($s.cil -replace '/', '\')
    if (-not (Test-Path $cilSl) -or -not @(Get-ChildItem $cilSl -Force -ErrorAction SilentlyContinue).Count) { $bajtySluzby += [double]$s.velikost }
}
$gbModely = [math]::Round($bajtyModely / 1e9, 1); $gbSluzby = [math]::Round($bajtySluzby / 1e9, 1)
$higgsBude = (-not $BezHiggs -and ($JenHiggs -or $Plna))

$uzlyChybi = @(); $uzlyJine = @(); $uzlyBezGitu = @(); $uzlyVypnute = @(); $uzlyStejne = 0; $uzlyVlastniCizi = @()
if ($Ex -and $Plna -and -not $BezUzlu) {
    foreach ($u in $Uzly) {
        $cil = Join-Path $CN $u.nazev
        if (Test-Path "$cil.disabled") { $uzlyVypnute += $u.nazev; continue }
        if (-not (Test-Path $cil)) { $uzlyChybi += $u; continue }
        if ($u.zdroj -eq "nas") { if ($Pridane -notcontains $u.nazev) { $uzlyVlastniCizi += $u.nazev }; continue }
        $head = HeadUzlu $cil
        if (-not $head) { $uzlyBezGitu += $u.nazev }
        elseif (-not $u.commit) { $uzlyStejne++ }
        elseif (StejnyCommit $head $u.commit) { $uzlyStejne++ }
        else { $uzlyJine += "$($u.nazev) (máš $($head.Substring(0, 7)), zkoušeno s $($u.commit))" }
    }
}
$mistoProgram = 0
if ($Plna) { $mistoProgram = $(if ($Ex) { $GbNase + [math]::Round($uzlyChybi.Count * $GbUzel, 1) } else { $GbProgram }) }
elseif ($JenJadro -and -not $JenHiggs) { $mistoProgram = 1 }
if ($higgsBude) { $mistoProgram += $GbHiggs }

$potreba = @{}
$potreba[(Disk $Root)] = [double]$mistoProgram + $gbSluzby
if (-not $JenJadro -or $JenModely) { $dm = Disk $ModelsDir; if (-not $potreba.ContainsKey($dm)) { $potreba[$dm] = 0.0 }; $potreba[$dm] += $gbModely }
Zapis "Místo na disku — karty: $(if ($vybraneKarty.Count) { $vybraneKarty -join ', ' } else { '(žádné)' })"
Zapis ("   program {0:N1} GB (odhad) na {1}; modely karet: ke stažení {2} souborů = {3:N1} GB do {4} ({5} už tam je); služby (hlasy, Whisper…) {6:N1} GB" -f $mistoProgram, (Disk $Root), $pocetChybi, $gbModely, $ModelsDir, $pocetMam, $gbSluzby)
$malo = @()
foreach ($d in $potreba.Keys) {
    $volno = VolnoGB ($d + "\")
    if ($null -eq $volno) { Zapis "   $d — síťová cesta, volné místo neumím zjistit"; continue }
    $rezerva = 5
    $verdikt = $(if ($volno -lt $potreba[$d] + $rezerva) { "NESTAČÍ" } else { "stačí" })
    Zapis ("   disk {0} — potřeba {1:N1} GB + {2} GB rezerva, volných {3:N1} GB — {4}" -f $d, $potreba[$d], $rezerva, $volno, $verdikt)
    if ($verdikt -eq "NESTAČÍ") { $malo += ("na disku {0} je potřeba {1:N1} GB + {2} GB rezerva, volných je jen {3:N1} GB" -f $d, $potreba[$d], $rezerva, $volno) }
}
if ($malo.Count) {
    $rada = "Uvolni místo, zvol jiný disk (-Root, -ModelsDir), nebo počítej s méně kartami: -Karty zadne (jen program) či -Karty <id,id> (platná id: $($vsechnyKarty -join ', '))."
    if ($Nasucho -or $BezKontrolyMista) { Varuj "málo místa: $($malo -join '; '). $rada" }
    else { throw "NENÍ DOST MÍSTA NA DISKU — $($malo -join '; '). $rada Přeskočit kontrolu jde parametrem -BezKontrolyMista." }
}
if ($soukromeChybi.Count) { Varuj "$($soukromeChybi.Count) nutných souborů vybraných karet nemá veřejný odkaz a musíš je dodat ručně do $ModelsDir (stránka Modely je vypíše): $(($soukromeChybi | Select-Object -First 5) -join ', ')$(if ($soukromeChybi.Count -gt 5) { ' …' })" }

if ($Plna) {
if (-not $Ex) {
    if ($Nasucho) { if (Test-Path $EnvPy) { Plan "1 venv už je: $EnvDir" } else { Plan "1 vytvořit venv s Pythonem $($Py.python) v $EnvDir" } }
    else {
        if (-not (Test-Path $EnvPy)) { VytvorVenv $EnvDir }
        Zapis "python: $EnvPy ($(Vystup $EnvPy @('-c', 'import sys;print(sys.version.split()[0])')))"
        Ok "Python prostředí: $EnvDir"
    }
    $lock = Join-Path $Repo "manifest\requirements-lock.txt"
    $zamek = Join-Path $Tmp "zamek-verzi.txt"
    if ($Nasucho) { Plan "2 nainstalovat torch $($Py.torch) z $($Py.torch_index) a $(@(Get-Content $lock | Where-Object { $_.Trim() -and -not $_.StartsWith('#') }).Count) balíčků ze zámku requirements-lock.txt" }
    elseif ($BezPip) { Vynechano "balíčky Pythonu (-BezPip)" }
    else {
        $rc = Spust $EnvPy @("-m", "pip", "install", "-q", "--upgrade", "pip", "wheel")
        if ($rc) { throw "pip se nedostal na PyPI (kód $rc) – zkontroluj připojení / proxy" }
        $torchOk = Vystup $EnvPy @("-c", "import torch;print(torch.__version__)")
        if ($torchOk -ne $Py.torch) {
            Zapis "torch $($Py.torch) z $($Py.torch_index)"
            $rc = Spust $EnvPy @("-m", "pip", "install", "torch==$($Py.torch)", "torchvision==$($Py.torchvision)", "torchaudio==$($Py.torchaudio)", "--index-url", $Py.torch_index)
            if ($rc) { throw "pip torch selhal ($rc)" }
        } else { Zapis "torch už je: $torchOk" }
        Zapis "balíčky z requirements-lock.txt (--no-deps: zámek je úplný; co selže, jde do install-pip.log)"
        $rc = Spust $EnvPy @("-m", "pip", "install", "--no-deps", "-r", "`"$lock`"")
        if ($rc) {
            Zapis "hromadná instalace selhala – jedu po jednom (pomalé, ale přežije chybějící balíček)"
            $chyby = @()
            foreach ($radek in Get-Content $lock) {
                $r = $radek.Trim(); if (-not $r -or $r.StartsWith("#")) { continue }
                if ($r -match "^(torch|torchvision|torchaudio)==") { continue }
                $rc1 = Spust $EnvPy @("-m", "pip", "install", "-q", "--no-deps", "`"$r`"")
                if ($rc1) { $chyby += $r }
            }
            $chyby | Set-Content (Join-Path $Root "install-pip.log") -Encoding utf8
            if ($chyby.Count) { Varuj "$($chyby.Count) balíčků Pythonu se nepodařilo nainstalovat (seznam: $Root\install-pip.log) — uzly, které je potřebují, se nenačtou." }
        }
        Ok "torch $($Py.torch) a balíčky ze zámku"
        $n = ZapisZamek (Get-Content $lock) $zamek
        $script:PipZamek = $zamek
        Zapis "zámek verzí pro další kroky: $zamek ($n balíčků)"
    }
    if ($Nasucho) {
        if (Test-Path (Join-Path $ComfyDir "main.py")) { Plan "3 ComfyUI už je v $ComfyDir — přepnout na commit $($Comfy.commit.Substring(0, 9)) ($($Comfy.verze))" }
        else { Plan "3 stáhnout ComfyUI $($Comfy.verze) (commit $($Comfy.commit.Substring(0, 9))) do $ComfyDir" }
    } else {
        if (-not (Test-Path (Join-Path $ComfyDir "main.py"))) {
            if (Test-Path $ComfyDir) { Zapis "ComfyUI: $ComfyDir je neúplná (přerušené stahování) — mažu a stahuji znovu"; Remove-Item -Recurse -Force $ComfyDir }
            Zapis "ComfyUI: klon $($Comfy.repo)"
            $rc = Gitx @("clone", $Comfy.repo, "`"$ComfyDir`"")
            if ($rc) { throw "git clone ComfyUI selhal (kód $rc) — zkontroluj připojení a spusť instalaci znovu" }
        }
        $rc = Gitx @("checkout", "-q", $Comfy.commit) $ComfyDir
        if ($rc) { Gitx @("fetch", "-q", "origin") $ComfyDir | Out-Null; $rc = Gitx @("checkout", "-q", $Comfy.commit) $ComfyDir }
        if ($rc) { throw "ComfyUI: commit $($Comfy.commit) nejde vybrat" }
        Zapis "ComfyUI na commitu $($Comfy.commit) ($($Comfy.verze))"
        if (-not $BezPip) {
            $rc = Spust $EnvPy @("-m", "pip", "install", "-q", "-c", "`"$zamek`"", "-r", "`"$(Join-Path $ComfyDir 'requirements.txt')`"")
            if ($rc) { Varuj "requirements ComfyUI se se zámkem verzí nenainstalovaly celé (kód $rc) — viz výpis výš." }
        }
        Ok "ComfyUI $($Comfy.verze): $ComfyDir"
    }
}

if ($BezUzlu) { Vynechano "balíky uzlů (-BezUzlu)" }
else {
    if ($Ex) {
        Zapis "E2 balíky uzlů v $CN (manifest $($Uzly.Count)): chybí $($uzlyChybi.Count), stejná verze $uzlyStejne, jiná verze $($uzlyJine.Count), bez gitu $($uzlyBezGitu.Count), vypnuté $($uzlyVypnute.Count), naše už přítomné $($uzlyVlastniCizi.Count)"
        if ($uzlyJine.Count) { Zapis "   jiná verze než zkoušená (nechávám, jak jsou):"; $uzlyJine | ForEach-Object { Zapis "     $_" } }
        if ($uzlyBezGitu.Count) { Zapis "   bez gitu, verzi neznám (nechávám): $($uzlyBezGitu -join ', ')" }
        if ($uzlyVypnute.Count) { Zapis "   vypnuté v ComfyUI Manageru (nechávám vypnuté): $($uzlyVypnute -join ', ')" }
        if ($uzlyVlastniCizi.Count) { Zapis "   naše uzly, které už v ComfyUI jsou a nepřidal je tento instalátor (nepřepisuji): $($uzlyVlastniCizi -join ', ')" }
        if ($uzlyJine.Count -or $uzlyBezGitu.Count) { Varuj "$($uzlyJine.Count + $uzlyBezGitu.Count) balíků uzlů máš v jiné nebo neznámé verzi, než se kterou je server zkoušený — nepřepisuji je; kdyby některá karta hlásila chybu uzlu, aktualizuj ten balík v ComfyUI Manageru." }
        if ($uzlyVypnute.Count) { Varuj "balíky uzlů vypnuté v Manageru: $($uzlyVypnute -join ', ') — karty, které je potřebují, nepůjdou, dokud je nezapneš." }
    }
    $kInstalaci = @($(if ($Ex) { $uzlyChybi } else { $Uzly }))
    if ($Nasucho) {
        if ($Ex) {
            if ($kInstalaci.Count) { Plan "E2 doinstalovat $($kInstalaci.Count) chybějících balíků uzlů do $CN (≈ $([math]::Round($kInstalaci.Count * $GbUzel, 1)) GB):" }
            else { Plan "E2 žádný balík uzlů nechybí — do custom_nodes se nic nepřidá" }
            foreach ($u in $kInstalaci) { Plan "     + $($u.nazev)  $(if ($u.zdroj -eq 'nas') { '(náš, ze server\custom_nodes)' } elseif ($u.commit) { "($($u.url) @ $($u.commit))" } else { "($($u.url), poslední verze)" })" }
            if ($kInstalaci.Count) { Plan "   jejich requirements.txt nainstalovat se zámkem z 'pip freeze' tvého prostředí (žádná verze se nezmění)$(if ($PovolitZmenyBalicku) { ' — POZOR: -PovolitZmenyBalicku zámek vypíná' })" }
        } else {
            $bez = @($Uzly | Where-Object { $_.zdroj -eq "git" -and -not $_.commit }).Count
            Plan "4 nainstalovat $($Uzly.Count) balíků uzlů do $CN ($bez z nich bez připnutého commitu = poslední verze), requirements se zámkem verzí"
        }
    } else {
        New-Item -ItemType Directory -Force $CN | Out-Null
        if ($Ex -and -not $BezPip -and -not $PovolitZmenyBalicku) {
            $fr = Program $Python @("-m", "pip", "freeze")
            if ($fr.Kod -ne 0) { throw "pip freeze v tvém prostředí selhal ($(($fr.Err -split "`n" | Select-Object -Last 1))) — bez zámku verzí nic neinstaluji. (Vědomě bez zámku: -PovolitZmenyBalicku.)" }
            $zamek = Join-Path $Tmp "zamek-ciziho-prostredi.txt"
            $n = ZapisZamek ($fr.Out -split "`r?`n") $zamek
            $script:PipZamek = $zamek
            Zapis "   zámek verzí z tvého prostředí: $zamek ($n balíčků) — nainstalované verze se nezmění"
        }
        $uzlyNestazene = @(); $reqSelhaly = @(); $noveHead = @(); $novePridane = @()
        foreach ($u in $kInstalaci) {
            $cil = Join-Path $CN $u.nazev
            $novy = $false
            if ($u.zdroj -eq "nas") {
                $zdroj = Join-Path $Koren ($u.cesta -replace '/', '\')
                if (-not (Test-Path (Join-Path $zdroj "__init__.py"))) { $uzlyNestazene += $u.nazev; Zapis "  náš uzel chybí v repozitáři: $zdroj"; continue }
                if (Test-Path $cil) { Remove-Item -Recurse -Force $cil }
                Copy-Item -Recurse $zdroj $cil
                $novy = $true
                Zapis "uzel (náš): $($u.nazev)"
            } elseif ($u.zdroj -eq "git" -and $u.url) {
                if ((Test-Path $cil) -and -not (HeadUzlu $cil)) { Zapis "  $($u.nazev): neúplná složka — stahuji znovu"; Remove-Item -Recurse -Force $cil }
                if (-not (Test-Path $cil)) {
                    $docasny = "$cil.stahuje_se"
                    if (Test-Path $docasny) { Remove-Item -Recurse -Force $docasny }
                    $rc = Gitx @("clone", "-q", $u.url, "`"$docasny`"")
                    if ($rc) { $uzlyNestazene += $u.nazev; Zapis "  klon selhal: $($u.nazev)"; Remove-Item -Recurse -Force $docasny -ErrorAction SilentlyContinue; continue }
                    if ($u.commit) { $rc = Gitx @("checkout", "-q", $u.commit) $docasny; if ($rc) { Zapis "  commit $($u.commit) není: $($u.nazev) (zůstává poslední verze)"; $noveHead += $u.nazev } }
                    else { $noveHead += $u.nazev }
                    Move-Item $docasny $cil
                    $novy = $true
                } elseif ($u.commit) { $rc = Gitx @("checkout", "-q", $u.commit) $cil; if ($rc) { Zapis "  commit $($u.commit) není: $($u.nazev) (zůstává, jak je)" } }
                Zapis "uzel: $($u.nazev) $(if ($u.commit) { $u.commit } else { '(poslední verze)' })"
            } else { $uzlyNestazene += $u.nazev; continue }
            if ($Ex -and $novy) { $novePridane += $u.nazev }
            $req = Join-Path $cil "requirements.txt"
            if ((-not $BezPip) -and $u.pip -eq "seedvc" -and $Ex) {
                $argv = @("-m", "pip", "install", "-q")
                if ($script:PipZamek) { $argv += @("-c", "`"$($script:PipZamek)`"") }
                $rc = Spust $SrvPy ($argv + $SeedVcBalicky)
                if (-not $rc) { $rc = Spust $SrvPy @("-m", "pip", "install", "-q", "--no-deps", "descript-audiotools==0.7.2") }
                if (-not $rc) { $rc = Spust $SrvPy ($argv + @("tensorboard")) }
                if ($rc) { $reqSelhaly += $u.nazev; Zapis "  balíčky pro Seed-VC se nenainstalovaly (pokračuji)" }
            }
            if ((-not $BezPip) -and (Test-Path $req) -and $u.pip -eq "zamek") {
                $argv = @("-m", "pip", "install", "-q")
                if ($script:PipZamek) { $argv += @("-c", "`"$($script:PipZamek)`"") }
                $rc = Spust $SrvPy ($argv + @("-r", "`"$req`""))
                if ($rc) { $reqSelhaly += $u.nazev; Zapis "  requirements se zámkem verzí nejdou nainstalovat (pokračuji): $($u.nazev)" }
            }
        }
        if ($Ex) { $Pridane = @(($Pridane + $novePridane) | Sort-Object -Unique) }
        Ok "balíky uzlů: $(if ($Ex) { "přidáno $($novePridane.Count) chybějících do $CN" } else { "$($Uzly.Count - $uzlyNestazene.Count) z $($Uzly.Count) v $CN" })"
        if ($uzlyNestazene.Count) { Varuj "balíky uzlů, které se nepodařilo stáhnout: $($uzlyNestazene -join ', ') — karty, které je potřebují, nepůjdou; spusť instalaci znovu." }
        if ($reqSelhaly.Count) { Varuj "balíčky pro uzly $($reqSelhaly -join ', ') se nenainstalovaly (chtějí jiné verze, než drží zámek) — tyto uzly se nemusí načíst." }
        if ($noveHead.Count) { Zapis "uzly bez připnutého commitu (stažena poslední verze): $($noveHead -join ', ')" }
    }
}

$zaplatyProc = @(); $zaplatyOk = @()
if (-not $BezUzlu) {
    foreach ($z in $Zaplaty) {
        $b = $z.balik
        $u = $Uzly | Where-Object { $_.nazev -eq $b } | Select-Object -First 1
        $cil = Join-Path $CN $b
        $smi = $true
        if ($Ex -and $Pridane -notcontains $b) {
            if ($Nasucho -and (@($uzlyChybi | ForEach-Object { $_.nazev }) -contains $b)) { $smi = $true }
            elseif (-not (Test-Path $cil)) { $zaplatyProc += "$b chybí"; $smi = $false }
            else {
                $head = HeadUzlu $cil
                if (-not $head) { $zaplatyProc += "$b je bez gitu (verzi neznám)"; $smi = $false }
                elseif (-not (StejnyCommit $head $u.commit)) { $zaplatyProc += "$b je na $($head.Substring(0, 7)), záplata je pro $($u.commit.Substring(0, 7))"; $smi = $false }
            }
        }
        if (-not $smi) { continue }
        if ($Nasucho) { Plan "$(if ($Ex) { 'E3' } else { '5' }) záplata $b"; continue }
        if (-not (Test-Path $cil)) { $zaplatyProc += "$b se nenainstaloval"; continue }
        if ($z.skript) {
            $rc = Spust $SrvPy @("`"$(Join-Path $Koren ('server\patches\' + $z.skript))`"", "`"$(Join-Path $cil $z.soubor)`"")
            if ($rc) { $zaplatyProc += "$b (skript skončil kódem $rc — kotvy nesedí, soubor nezměněn)"; continue }
        } else {
            foreach ($k in $z.kopie) {
                $zdroj = Join-Path $Koren ("server\patches\" + $k[0]); $cilS = Join-Path $cil $k[1]
                if (-not (Test-Path $cilS)) { $zaplatyProc += "$b (chybí $($k[1]))"; continue }
                if (-not (Test-Path "$cilS.puvodni")) { Copy-Item $cilS "$cilS.puvodni" }
                Copy-Item $zdroj $cilS -Force
            }
        }
        $zaplatyOk += $b
    }
}
$zaplatyAno = ($zaplatyProc.Count -eq 0)
if ($zaplatyProc.Count) {
    Varuj "některé záplaty uzlů jsem NENASADIL: $($zaplatyProc -join '; '). Cizí verze nepřepisuji. Bez nich může zlobit navazování úseků filmu s postavou (Latent-Continuation), LoRA u Turbo, Úprava obrázku (PixelDriftFix) nebo Změnit hlas (Seed-VC)."
    Vynechano "část záplat uzlů ($($zaplatyProc.Count))"
}
if ($zaplatyOk.Count) { Ok "záplaty uzlů: $($zaplatyOk -join ', ')" }
if (-not $Nasucho -and -not $BezPip) {
    $t = Vystup $SrvPy @("-c", "import torch;print(torch.__version__, torch.version.cuda, int(torch.cuda.is_available()))")
    if (-not $t) { throw "Po instalaci uzlů nejde 'import torch' — prostředí je poškozené. $(if ($Ex) { 'Obnov torch ve svém prostředí.' } else { 'Smaž složku ' + $EnvDir + ' a spusť instalaci znovu.' })" }
    $c = ($t -split "`n" | Select-Object -Last 1).Trim() -split '\s+'
    $cekam = $(if ($Ex) { $ExTorch } else { $Py.torch })
    if ($c[0] -ne $cekam) {
        $jak = $(if ($Ex) { "Vrať ho: `"$Python`" -m pip install torch==$cekam (z indexu, ze kterého jsi ho instaloval)." } else { "Spusť instalaci znovu — krok 2 vrátí $cekam." })
        throw "TORCH BYL PŘEPSÁN: po instalaci uzlů je v prostředí torch $($c[0]) místo $cekam. $jak"
    }
    if ($c[1] -eq "None") { throw "TORCH JE BEZ CUDA: v prostředí je verze pro procesor ($($c[0])). $(if ($Ex) { 'Nainstaluj si torch s CUDA.' } else { 'Spusť instalaci znovu — krok 2 nainstaluje ' + $Py.torch + '.' })" }
    if ($c[2] -ne "1") { Varuj "torch $($c[0]) (CUDA $($c[1])) grafiku nevidí — zkontroluj ovladač NVIDIA (potřeba 580 a novější). Generování nepůjde, dokud ji torch neuvidí." }
    else { Ok "torch $($c[0]) s CUDA $($c[1]) — grafika je vidět, verze se instalací uzlů nezměnila" }
}
$script:PipZamek = $null
}

if (-not $JenJadro) {
    $slozky = @{}
    foreach ($pr in $Manifest.modely.PSObject.Properties) { $slozky[$pr.Value.slozka] = $true }
    if ($Ex) {
        if ($Nasucho) { Plan "E4 modely stahovat do $ModelsDir; do tvého ComfyUI se nezapisuje žádný extra_model_paths.yaml; stahovač si tam založí složku .pocketcomfy (fronta stahování)" }
        elseif (-not (Test-Path $ModelsDir)) { New-Item -ItemType Directory -Force $ModelsDir | Out-Null }
    } elseif ($Nasucho) { Plan "6 složka modelů $ModelsDir ($($slozky.Count) podsložek) a $ComfyDir\extra_model_paths.yaml" }
    else {
        New-Item -ItemType Directory -Force $ModelsDir | Out-Null
        foreach ($s in $slozky.Keys) { New-Item -ItemType Directory -Force (Join-Path $ModelsDir $s) | Out-Null }
        $yaml = "pocketcomfy:`n    base_path: $ModelsDir`n    is_default: true`n"
        $vsechny = @($slozky.Keys | ForEach-Object { $_.Split("/")[0] }) + @(Get-ChildItem -Directory $ModelsDir | ForEach-Object { $_.Name }) | Sort-Object -Unique
        foreach ($d in $vsechny) { $yaml += "    ${d}: $d`n" }
        if (Test-Path $ComfyDir) {
            [IO.File]::WriteAllText((Join-Path $ComfyDir "extra_model_paths.yaml"), $yaml, (New-Object Text.UTF8Encoding($false)))
            Zapis "modely: $ModelsDir ($($slozky.Count) složek z manifestu, $($vsechny.Count) v extra_model_paths.yaml)"
        } else { Zapis "modely: $ModelsDir (ComfyUI v $ComfyDir ještě není, extra_model_paths.yaml zapíše plná instalace)" }
    }
    if (-not $Nasucho) { Ok "složka modelů: $ModelsDir" }
    if ($Modely -ne "web") {
        $sm = Join-Path $PSScriptRoot "stahni_modely.py"
        $argv = @("`"$sm`"", "--manifest", "`"$(Join-Path $Repo 'manifest\modely.json')`"", "--models-dir", "`"$ModelsDir`"", "--karty", ($(if ($vybraneKarty.Count) { $vybraneKarty -join ',' } else { "zadne" })))
        foreach ($d in $DalsiModely) { $argv += @("--dalsi", "`"$d`"") }
        if ($ModelyVolitelne) { $argv += "--volitelne" }
        if ($SouhlasLicence) { $argv += "--souhlas" }
        if ($ModelyZ) { $argv += @("--z", "`"$ModelyZ`"") }
        if ($Modely -eq "overit") { $argv += "--jen-overit" }
        if ($Nasucho) { $argv += "--nasucho" }
        $pyM = $(if (Test-Path $SrvPy) { $SrvPy } else { NajdiPython; $PythonExe })
        if (-not (Test-Path $pyM) -and $pyM -match ' ') { $casti = $pyM -split ' '; $exeM = $casti[0]; $argv = @($casti[1..($casti.Count - 1)]) + $argv } else { $exeM = $pyM }
        if ($HfToken) { $env:HF_TOKEN = $HfToken }
        $rc = Spust2 $exeM $argv
        if ($rc -eq 0) { if (-not $Nasucho) { Ok "modely karet ($Modely): $ModelsDir" } }
        else { Varuj "stahování / ověření modelů skončilo kódem $rc (viz výpis výš) — chybějící soubory stáhne stránka Modely ve webu." }
    }
}

$cfg = [ordered]@{}
if (-not $Nasucho -and (Test-Path $CfgCesta)) { try { $cfg = ZObjektu (Get-Content $CfgCesta -Raw -Encoding UTF8 | ConvertFrom-Json) } catch { Zapis "config.json nejde přečíst, zakládám nový" } }
if (-not $cfg.Contains("porty")) { $cfg["porty"] = [ordered]@{} }
if ($Plna) {
    $cfg["python"] = $SrvPy; $cfg["comfyui_dir"] = $ComfyDir
    $cfg["porty"]["comfyui"] = $Port
    if ($Ex) {
        if ((Split-Path -Leaf $ComfyEnvRoot) -eq "python_embeded") { if ($cfg.Contains("env_root")) { $cfg.Remove("env_root") } } else { $cfg["env_root"] = $ComfyEnvRoot }
        $par = @("--preview-method", "latent2rgb"); if ($Sage) { $par += "--use-sage-attention" }
        $cfg["comfyui_parametry"] = $par
        if ($ComfyParametry) { $cfg["comfyui_dalsi_parametry"] = @($ComfyParametry -split '\s+' | Where-Object { $_ }) }
        $cfg["comfyui_autostart"] = (-not $NespoustetComfy)
        $cfg["logy"] = Join-Path $Root "logs_server"
        $cfg["sluzby_dir"] = $Root
        $cfg["models_dalsi_dirs"] = @($DalsiModely)
    } else {
        $cfg["env_root"] = $EnvDir
        $sageA = (Program $EnvPy @("-c", "import sageattention")).Kod -eq 0
        $par = @("--vram-headroom", "3", "--disable-pinned-memory", "--disable-fast-disk", "--preview-method", "latent2rgb")
        if ($sageA) { $par += "--use-sage-attention" } else { Zapis "sageattention v prostředí není — ComfyUI poběží bez --use-sage-attention" }
        $cfg["comfyui_parametry"] = $par
        if (-not $cfg["porty"].Contains("comfyui_launcher")) { $cfg["porty"]["comfyui_launcher"] = 8190 }
        if (-not $cfg["porty"].Contains("higgs_launcher")) { $cfg["porty"]["higgs_launcher"] = 8191 }
    }
}
if (-not $JenJadro) {
    $cfg["models_dir"] = $ModelsDir
    $cfg["manifest_modely"] = Join-Path $Repo "manifest\modely.json"
    if ($HfToken) { $cfg["hf_token"] = $HfToken; Zapis "config: hf_token nastaven (délka $($HfToken.Length))" }
    if ($CivitaiToken) { $cfg["civitai_token"] = $CivitaiToken; Zapis "config: civitai_token nastaven (délka $($CivitaiToken.Length))" }
}
if (-not $cfg["porty"].Contains("server")) { $cfg["porty"]["server"] = $ServerPort }
function ZapisConfig {
    if ($Nasucho) { return }
    $json = ($cfg | ConvertTo-Json -Depth 6) -replace '("(comfyui_dalsi_parametry|comfyui_parametry|models_dalsi_dirs|vlastni_moduly|povolene_hosty|povolene_originy|python_parametry)":\s*)\{\s*\}', '$1[]'
    [IO.File]::WriteAllText($CfgCesta, $json, (New-Object Text.UTF8Encoding($false)))
}
function ZapisStav {
    if ($Nasucho) { return }
    $s = [ordered]@{
        rezim = $(if ($Ex) { "existujici" } else { "vlastni" })
        root = $Root; comfyui_dir = $ComfyDir; python = $SrvPy; models_dir = $ModelsDir
        pridane_uzly = @($Pridane)
        zaplaty_nasazeny = [bool]($zaplatyAno -and $Plna)
        zmeneno = (Get-Date -Format "yyyy-MM-dd HH:mm:ss")
    }
    $json = ($s | ConvertTo-Json -Depth 3) -replace '("pridane_uzly":\s*)\{\s*\}', '$1[]'
    [IO.File]::WriteAllText($StavCesta, $json, (New-Object Text.UTF8Encoding($false)))
}
if ($Nasucho) {
    Plan "7 zapsat ${CfgCesta}: python=$SrvPy, comfyui_dir=$ComfyDir, porty.comfyui=$Port, porty.server=$ServerPort, models_dir=$ModelsDir$(if ($Ex) { ", comfyui_parametry=[--preview-method latent2rgb$(if ($Sage) { ' --use-sage-attention' })], comfyui_autostart=$(-not $NespoustetComfy), logy=$Root\logs_server, sluzby_dir=$Root" })"
    if ($Ex) { Plan "   zapsat $StavCesta (režim, cesta k ComfyUI, seznam přidaných uzlů — podle něj odinstalace smaže jen naše)" }
} else {
    ZapisConfig; if ($Plna -or -not (Test-Path $StavCesta)) { ZapisStav }
    Zapis "config: $CfgCesta"
}

if (-not $JenModely) {
$JreDir = Join-Path $Root "jre"; $JavaExe = Join-Path $JreDir "bin\java.exe"
$Art = Join-Path $Repo "artefakty"
$ArtJar = Join-Path $Art "pocketcomfy-core-server.jar"
$ArtMan = Join-Path $Repo "manifest\artefakty.json"
$am = $null; if (Test-Path $ArtMan) { $am = Get-Content $ArtMan -Raw -Encoding UTF8 | ConvertFrom-Json }
if ($am -and -not $am.url) { $am = $null }
if ($Nasucho) {
    if (Test-Path $JavaExe) { Plan "8 JRE už je: $JreDir" } else { Plan "8 stáhnout JRE Temurin 21 (49 MB, SHA-256 $($JreSha256.Substring(0, 12))…) do $JreDir (145 MB)" }
    if ($am) { Plan "9 jádro + web $($am.verze) z vydání $($am.vydani) ($('{0:N1} MB' -f ($am.velikost / 1MB)), SHA-256 ověřen) do $Root\jadro" }
    Plan "10 doplnit config: java, core_jar, zdroje, web_dist, porty.server=$ServerPort, porty.core=$CorePort"
} else {
if (-not (Test-Path $JavaExe)) {
    $zip = Join-Path $Root "jre-temurin21.zip"; $tmpJre = Join-Path $Root "jre_tmp"
    Zapis "JRE: stahuji $JreUrl"
    [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
    (New-Object Net.WebClient).DownloadFile($JreUrl, $zip)
    if ($JreSha256) {
        $h = (Get-FileHash $zip -Algorithm SHA256).Hash.ToLower()
        if ($h -ne $JreSha256.ToLower()) { Remove-Item $zip -Force; throw "JRE: kontrolní součet staženého souboru nesedí ($h, čekal jsem $JreSha256) — stahování se přerušilo nebo soubor někdo změnil. Spusť instalaci znovu." }
    } else { Varuj "JRE staženo z vlastní adresy bez kontrolního součtu (-JreSha256 prázdné)." }
    foreach ($s in @($tmpJre, $JreDir)) { if (Test-Path $s) { Remove-Item -Recurse -Force $s } }
    Expand-Archive -Path $zip -DestinationPath $tmpJre -Force
    $vnitrni = Get-ChildItem -Directory $tmpJre | Select-Object -First 1
    if (-not $vnitrni -or -not (Test-Path (Join-Path $vnitrni.FullName "bin\java.exe"))) { throw "JRE: v archivu není bin\java.exe" }
    Move-Item $vnitrni.FullName $JreDir
    Remove-Item -Recurse -Force $tmpJre -ErrorAction SilentlyContinue; Remove-Item $zip -Force -ErrorAction SilentlyContinue
}
$javaVerze = VystupErr $JavaExe @("-version")
if (-not $javaVerze -or $javaVerze -notmatch "version") { throw "JRE: $JavaExe -version nefunguje" }
Zapis "JRE: $(($javaVerze -split "`n")[0].Trim()) ($JreDir)"
Ok "Java (JRE Temurin 21): $JreDir"
$cfg["java"] = $JavaExe

$ArtVerze = ""; if (Test-Path (Join-Path $Art "VERZE")) { $ArtVerze = (Get-Content (Join-Path $Art "VERZE") -Raw).Trim() }
if ($ArtefaktyZip -or ($am -and ((-not (Test-Path $ArtJar)) -or ($ArtVerze -ne $am.verze -and (Test-Path (Join-Path $Art "STAZENO.txt")))))) {
    $zip = $ArtefaktyZip
    if (-not $zip) {
        $zip = Join-Path $Tmp $am.soubor
        Zapis "artefakty: stahuji $($am.url) ($('{0:N1} MB' -f ($am.velikost / 1MB)))"
        [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
        (New-Object Net.WebClient).DownloadFile($am.url, $zip)
        $h = (Get-FileHash $zip -Algorithm SHA256).Hash.ToLower()
        if ($h -ne $am.sha256) { Remove-Item $zip -Force; throw "artefakty: kontrolní součet nesedí ($h, čekal jsem $($am.sha256))" }
    }
    if (Test-Path $Art) { Remove-Item -Recurse -Force $Art }
    Expand-Archive -Path $zip -DestinationPath $Art -Force
    if (-not $ArtefaktyZip) { Remove-Item $zip -Force }
    Set-Content -Path (Join-Path $Art "STAZENO.txt") -Value $(if ($ArtefaktyZip) { $ArtefaktyZip } else { $am.url }) -Encoding ascii
    Zapis "artefakty: rozbaleno do $Art (verze $((Get-Content (Join-Path $Art 'VERZE') -Raw).Trim()))"
}
if (-not (Test-Path $ArtJar)) {
    Varuj "jádro serveru a web se NENAINSTALOVALY (chybí artefakty\pocketcomfy-core-server.jar a manifest\artefakty.json) — web ani appka nepůjdou. Vývojář: install\sestav_artefakty.ps1 -AppRepo <repo appky>."
    Vynechano "jádro + web (chybí artefakty)"
} else {
    $Jadro = Join-Path $Root "jadro"
    New-Item -ItemType Directory -Force $Jadro | Out-Null
    Copy-Item $ArtJar (Join-Path $Jadro "pocketcomfy-core-server.jar") -Force
    foreach ($s in @("VERZE", "ZDROJ.txt")) { if (Test-Path (Join-Path $Art $s)) { Copy-Item (Join-Path $Art $s) (Join-Path $Jadro $s) -Force } }
    foreach ($slozka in @("zdroje", "web")) {
        $z = Join-Path $Art $slozka; $c = Join-Path $Jadro $slozka
        if (Test-Path $z) {
            if (Test-Path $c) { Remove-Item -Recurse -Force $c }
            Copy-Item -Recurse $z $c
            Zapis "jadro\${slozka}: $((Get-ChildItem $c -Recurse -File).Count) souborů"
        } else { Varuj "artefakty\$slozka chybí — $(if ($slozka -eq 'web') { 'webové rozhraní nebude' } else { 'jádro nebude mít šablony karet' })." }
    }
    $verze = ""; if (Test-Path (Join-Path $Jadro "VERZE")) { $verze = (Get-Content (Join-Path $Jadro "VERZE") -Raw).Trim() }
    Zapis "jádro: $Jadro\pocketcomfy-core-server.jar ($('{0:N1} MB' -f ((Get-Item $ArtJar).Length / 1MB))), verze $verze"
    Ok "jádro serveru a web $verze`: $Jadro"

    $cfg["core_jar"] = Join-Path $Jadro "pocketcomfy-core-server.jar"
    $cfg["zdroje"] = Join-Path $Jadro "zdroje"
    $cfg["web_dist"] = Join-Path $Jadro "web"
    $cfg["verze_soubor"] = Join-Path $Jadro "VERZE"
    $cfg["porty"]["server"] = $ServerPort
    $cfg["porty"]["core"] = $CorePort
    if (-not $cfg.Contains("comfyui_dalsi_parametry")) { $cfg["comfyui_dalsi_parametry"] = @() }
    if (-not $cfg.Contains("higgs")) { $cfg["higgs"] = [ordered]@{ studio_port = 7860 } }
    if (-not $cfg.Contains("kompatibilni_porty")) { $cfg["kompatibilni_porty"] = $true }
    if (-not $cfg["porty"].Contains("comfyui_launcher")) { $cfg["porty"]["comfyui_launcher"] = 8190 }
    if (-not $cfg["porty"].Contains("higgs_launcher")) { $cfg["porty"]["higgs_launcher"] = 8191 }
    ZapisConfig
    Zapis "config doplněn: java, core_jar, zdroje, web_dist, porty.server=$ServerPort, porty.core=$CorePort"
}
}
}

$PortSrv = $cfg["porty"]["server"]
$adresaWebu = "http://127.0.0.1:$PortSrv"
$prikazStart = "`"$SrvPy`" `"$(Join-Path $Repo 'launcher\pocketcomfy_server.py')`""
if (-not $JenJadro) {
    $adresa = "$adresaWebu/sprava-modelu"
    if ($Nasucho) { Plan "11 spustit server ($prikazStart) a otevřít $adresa — výběr karet a stahování modelů na pozadí$(if ($BezProhlizece) { ' (s -BezProhlizece jen vypsat adresu)' })" }
    else {
        $bezi = $false
        try { $null = Invoke-RestMethod "$adresaWebu/status" -TimeoutSec 3; $bezi = $true } catch {}
        if ($BezProhlizece) { Zapis "modely: výběr karet na $adresa (server $(if ($bezi) { 'už běží' } else { 'zatím neběží' }))" }
        else {
            if (-not $bezi) {
                if (-not (Test-Path $SrvPy)) { Zapis "modely: $SrvPy chybí — výběr karet otevři později na $adresa" }
                else {
                    Start-Process -FilePath $SrvPy -ArgumentList @("`"$(Join-Path $Repo 'launcher\pocketcomfy_server.py')`"", "--config", "`"$CfgCesta`"") -WorkingDirectory $Repo -WindowStyle Minimized
                    foreach ($i in 1..20) { Start-Sleep 1; try { $null = Invoke-RestMethod "$adresaWebu/status" -TimeoutSec 2; $bezi = $true; break } catch {} }
                }
            }
            if ($bezi) { Start-Process $adresa; Zapis "modely: otevřen výběr karet $adresa (stahování běží na pozadí, okno serveru nechat běžet)" }
            else { Varuj "server do 20 s nenaběhl — výběr karet otevři ručně na $adresa (logy: $Root\logs_server)" }
        }
    }
}

$coBezHiggs = "Bez hlasů nepůjde: karta Dialogy s hlasy z knihovny, namluvené repliky ve Filmu ze storyboardu a klonování hlasu. Ostatní karty fungují."
if ($BezHiggs -and ($JenHiggs -or $Plna)) { Vynechano "hlasy Higgs (-BezHiggs). $coBezHiggs" }
if ($higgsBude) {
    $Hg = Get-Content (Join-Path $Repo "manifest\higgs.json") -Raw -Encoding UTF8 | ConvertFrom-Json
    $HiggsRoot = Join-Path $Root "higgs"; $HiggsApp = Join-Path $HiggsRoot "app"; $HiggsEnv = Join-Path $HiggsRoot "env"
    $HiggsPy = Join-Path $HiggsEnv "Scripts\python.exe"
    $higgsDostupny = Test-Path (Join-Path $HiggsApp ".git")
    if (-not $higgsDostupny) {
        $env:GIT_TERMINAL_PROMPT = "0"
        $higgsDostupny = (Program $Git @("ls-remote", "--quiet", $Hg.repo, "HEAD")).Kod -eq 0
        Remove-Item Env:\GIT_TERMINAL_PROMPT
    }
    if (-not $higgsDostupny) {
        Varuj "HLASY HIGGS SE NENAINSTALOVALY: repozitář $($Hg.repo) není z tohoto počítače dostupný (připojení, proxy). $coBezHiggs Později: install.ps1 -Root `"$Root`" -JenHiggs."
        Vynechano "hlasy Higgs (repozitář Studia není dostupný)"
    } elseif ($Nasucho) {
        Plan "12 Higgs Audio Studio: klon $($Hg.repo) @ $($Hg.commit.Substring(0, 9)) do $HiggsApp, vlastní venv $HiggsEnv (≈ $GbHiggs GB), config higgs.root/app_dir/python/env_root"
    } else {
        foreach ($s in @("models", "voices", "logs_launcher", "storyboardy", "ukazky_cache")) { New-Item -ItemType Directory -Force (Join-Path $HiggsRoot $s) | Out-Null }
        if (-not (Test-Path (Join-Path $HiggsApp ".git"))) {
            if (Test-Path $HiggsApp) { Remove-Item -Recurse -Force $HiggsApp }
            Zapis "higgs: git clone $($Hg.repo)"
            $rc = Gitx @("clone", "--quiet", $Hg.repo, "`"$HiggsApp`"")
            if ($rc -ne 0) { throw "klon Studia selhal (kód $rc) — zkontroluj připojení k $($Hg.repo)" }
        }
        $rc = Gitx @("-C", "`"$HiggsApp`"", "checkout", "--quiet", $Hg.commit)
        if ($rc -ne 0) { $null = Gitx @("-C", "`"$HiggsApp`"", "fetch", "--quiet"); $rc = Gitx @("-C", "`"$HiggsApp`"", "checkout", "--quiet", $Hg.commit) }
        if ($rc -ne 0) { throw "checkout $($Hg.commit) selhal" }
        Zapis "higgs: Studio v $HiggsApp na $($Hg.commit.Substring(0, 9))"
        if (-not (Test-Path $HiggsPy)) { VytvorVenv $HiggsEnv }
        if (-not $BezPip) {
            $req = Join-Path $Repo $Hg.requirements; $con = Join-Path $Repo $Hg.constraints
            $rc = Spust $HiggsPy @("-m", "pip", "install", "--quiet", "--upgrade", "pip", "wheel")
            $rc = Spust $HiggsPy @("-m", "pip", "install", "--quiet", "-c", "`"$con`"", "--extra-index-url", $Hg.torch_index, "torch", "torchaudio")
            if ($rc -ne 0) { throw "pip torch (cu128) pro Higgs selhal (kód $rc)" }
            $rc = Spust $HiggsPy @("-m", "pip", "install", "--quiet", "-c", "`"$con`"", "-r", "`"$req`"")
            if ($rc -ne 0) { throw "pip requirements Higgs selhal (kód $rc) — viz $Log" }
            $v = Vystup $HiggsPy @("-c", "import torch, transformers; print(torch.__version__, transformers.__version__, torch.cuda.is_available())")
            Zapis "higgs: torch/transformers/cuda = $v"
        }
        if (-not $cfg.Contains("higgs") -or -not ($cfg["higgs"] -is [System.Collections.IDictionary])) { $cfg["higgs"] = [ordered]@{} }
        foreach ($stary in @("spoustet", "port", "autostart")) { if ($cfg["higgs"].Contains($stary)) { $cfg["higgs"].Remove($stary) } }
        $cfg["higgs"]["root"] = $HiggsRoot
        $cfg["higgs"]["app_dir"] = $(if (Test-Path (Join-Path $HiggsApp "app\run.py")) { Join-Path $HiggsApp "app" } else { $HiggsApp })
        $cfg["higgs"]["python"] = $HiggsPy
        $cfg["higgs"]["env_root"] = $HiggsEnv
        if (-not $cfg["higgs"].Contains("studio_port")) { $cfg["higgs"]["studio_port"] = 7860 }
        $cfg["sluzby_dir"] = $Root
        ZapisConfig
        Ok "hlasy Higgs (Studio): $HiggsRoot — model (9,3 GB) si stáhni na stránce Modely, služba 'Hlasy'"
    }
}
if (-not $Nasucho) { ZapisStav }

$r = @()
$r += ""
if (-not (Get-Command ffmpeg -ErrorAction SilentlyContinue) -or -not (Get-Command ffprobe -ErrorAction SilentlyContinue)) {
    Varuj "chybí ffmpeg a ffprobe v PATH: titulky, akční střih a ruchy filmu nepůjdou. Nainstaluješ je příkazem: winget install Gyan.FFmpeg (pak server i ComfyUI spusť znovu). / ffmpeg and ffprobe are missing: film subtitles, dynamic editing and ambience will not work. Install: winget install Gyan.FFmpeg"
}
$r += "================ SOUHRN $(if ($Nasucho) { 'SUCHÉHO BĚHU (nic se nenainstalovalo ani nezapsalo)' } else { 'INSTALACE' }) ================"
$r += "Režim: $rezimText"
$r += "Složka serveru: $Root"
if (-not $Nasucho) {
    $r += ""; $r += "NAINSTALOVÁNO / PŘIPRAVENO:"
    foreach ($x in $script:Hotovo) { $r += "  + $x" }
    if ($Ex -and $Pridane.Count) { $r += "  + do tvého ComfyUI přidáno celkem $($Pridane.Count) balíků uzlů (seznam: $StavCesta)" }
}
if ($script:Preskoceno.Count) { $r += ""; $r += "PŘESKOČENO:"; foreach ($x in $script:Preskoceno) { $r += "  - $x" } }
if ($script:Pozor.Count) { $r += ""; $r += "POZOR (přečti si):"; foreach ($x in $script:Pozor) { $r += "  ! $x" } }
$r += ""
$r += ("Místo: program ≈ {0:N1} GB, modely vybraných karet ke stažení ≈ {1:N1} GB ({2} souborů), služby ≈ {3:N1} GB." -f $mistoProgram, $gbModely, $pocetChybi, $gbSluzby)
$r += "Web na tomto počítači:  $adresaWebu   (modely: $adresaWebu/sprava-modelu)"
$r += "Spustit ručně:   $prikazStart"
$r += "Zastavit:        powershell -Command `"Invoke-RestMethod -Method Post $adresaWebu/vypnout`"   (jen z tohoto počítače)"
$r += "Automatické spouštění po přihlášení: powershell -ExecutionPolicy Bypass -File `"$(Join-Path $PSScriptRoot 'autostart.ps1')`" -Root `"$Root`" -Spustit"
$r += "Odinstalace:     powershell -ExecutionPolicy Bypass -File `"$(Join-Path $PSScriptRoot 'odinstalovat.ps1')`" -Root `"$Root`""
if ($Ex) {
    $r += "Tvoje ComfyUI:   $ComfyDir (Python $Python, port $Port) — instalátor v něm nezměnil verzi ComfyUI, torch ani nainstalovaných balíčků."
    if ($ExBezi -and -not $Nasucho -and $Pridane.Count) { $r += "                 ComfyUI právě běží: přidané uzly se načtou až po jeho restartu." }
}
if (-not $Nasucho -and -not $Ex) { $r += "Ověření:         powershell -File `"$(Join-Path $PSScriptRoot 'over.ps1')`" -Root `"$Root`" -Cpu" }
$r += "Tokeny Hugging Face / Civitai (kvůli modelům s licencí) zadáš ve webu v Nastavení."
$r += "Appka v telefonu / phone app: adresa je ve webu v Nastavení / the address is in the web under Settings (Tailscale na PC i v telefonu, stejný účet)."
$r | ForEach-Object { Write-Host $_ }
if (-not $Nasucho) {
    [IO.File]::WriteAllLines((Join-Path $Root "instalace-souhrn.txt"), [string[]]$r, (New-Object Text.UTF8Encoding($true)))
    Add-Content -Path $Log -Value ($r -join "`r`n") -Encoding utf8
    Zapis "== HOTOVO (souhrn: $Root\instalace-souhrn.txt)"
}
