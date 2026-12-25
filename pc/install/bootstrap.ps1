<#
PocketComfy pro PC — instalace jedním příkazem na Windows PC s grafikou NVIDIA (bez práv správce).
PocketComfy for PC — one-command install on a Windows PC with an NVIDIA GPU (no admin rights).

Spuštění / Run (PowerShell) — soubor se nejdřív stáhne a pak spustí (ne `irm | iex`: soubor má BOM kvůli
PowerShellu 5.1 a iex by ho četl jako text; a parametry by nešly předat):
  irm https://raw.githubusercontent.com/Promptlab37/PocketComfy/main/pc/install/bootstrap.ps1 -OutFile "$env:TEMP\pocketcomfy.ps1"
  powershell -ExecutionPolicy Bypass -File "$env:TEMP\pocketcomfy.ps1" [parametry]
Bez parametrů se spustí průvodce (čeština / English): zeptá se na jazyk, režim, složku a případně cestu k ComfyUI.
Without parameters a guide starts (Czech / English): language, mode, folder and the path to your ComfyUI.

DVA REŽIMY
  A) nemám ComfyUI (výchozí):      … -File "$env:TEMP\pocketcomfy.ps1" [-Root D:\PocketComfy]
  B) mám ComfyUI a chci ho použít: … -File "$env:TEMP\pocketcomfy.ps1" -ExistujiciComfy D:\ComfyUI
         [-Python <python.exe toho ComfyUI>] [-ComfyAdresa http://127.0.0.1:8188] [-NespoustetComfy]
     V režimu B se nic nepřeinstalovává: ComfyUI, jeho Python, torch i verze balíčků zůstávají, doplní se jen chybějící
     uzly a naše část (jádro, web, spouštěč) do vlastní složky -Root. Na nic se neptá — vše se zadává parametry.
Další parametry: [-Verze <značka>|main] [-Nasucho] [-Karty <id,id>|vse|zadne] [-BezAutostartu] [-BezHiggs] [-BezKontroly]
                 [-Zdroj <složka s repem>] [-ArtefaktyZip <zip>] [-ServerPort 8197] [-BezProhlizece]
                 [-Jazyk cs|en] [-BezDotazu] [-Modely web|ted|overit] [-SouhlasLicence]
  -BezDotazu  nic se neptat (instalace z jiného skriptu); bez -Root a -ExistujiciComfy = režim A na disk s nejvíc místem.
  -Nasucho  suchý běh: nic neinstaluje, jen vypíše plán (co, kam, kolik GB). Bez -Zdroj si stáhne jen samotný
            instalátor (pár MB) do dočasné složky a po výpisu ji smaže.
  -Verze    značka vydání, která se nainstaluje (výchozí = připnutá níž); `-Verze main` = vývojová větev.

Co udělá:
  1. kontrola počítače: 64bit Windows 10/11, grafika NVIDIA, ovladač, VRAM, místo na disku
  2. nástroje do <Root>\tools bez instalace do systému: uv (správce Pythonu) → Python 3.12, MinGit (když git v systému není);
     staženo z GitHubu na přišpendlené verzi a ověřeno SHA-256
  3. zdroj: git clone repa PocketComfy (jen složky pc a server, mělce) na značku vydání do <Root>\server
     (nebo -Zdroj = už stažené repo)
  4. pc\install\install.ps1 (režim A: venv, torch, ComfyUI, uzly; režim B: jen chybějící uzly; oba: JRE, jádro + web, Higgs)
  5. pc\install\autostart.ps1 -Spustit (server se spouští při přihlášení, skrytě) a s Tailscale i `tailscale serve`
  6. otevře web na stránce Modely — tam si člověk vybere karty a modely se stáhnou na pozadí
Parametry jdou zadat i proměnnými prostředí: POCKETCOMFY_ROOT, POCKETCOMFY_VERZE, POCKETCOMFY_COMFYUI (= -ExistujiciComfy),
POCKETCOMFY_PYTHON (= -Python), POCKETCOMFY_COMFY_ADRESA (= -ComfyAdresa).
#>
param(
    [string]$Root = "",
    [Alias("Vetev")][string]$Verze = "",
    [string]$Zdroj = "",
    [string]$ArtefaktyZip = "",
    [int]$ServerPort = 8197,
    [string]$ExistujiciComfy = "",
    [string]$Python = "",
    [string]$ComfyAdresa = "",
    [switch]$NespoustetComfy,
    [string]$Karty = "",
    [switch]$Nasucho,
    [switch]$BezAutostartu,
    [switch]$BezHiggs,
    [switch]$BezKontroly,
    [switch]$BezProhlizece,
    [ValidateSet("", "cs", "en")][string]$Jazyk = "",
    [switch]$BezDotazu,
    [ValidateSet("web", "ted", "overit")][string]$Modely = "web",
    [switch]$SouhlasLicence
)
$ErrorActionPreference = "Stop"
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
$ProgressPreference = "SilentlyContinue"

$RepoUrl = "https://github.com/Promptlab37/PocketComfy.git"
$PripnutaVerze = "v0.18"
$UvUrl = "https://github.com/astral-sh/uv/releases/download/0.12.23/uv-x86_64-pc-windows-msvc.zip"
$UvSha = "75d05de6762778c31ee183398de7dd15093fad0ed90b1f236d8205ea5ec00c90"
$GitUrl = "https://github.com/git-for-windows/git/releases/download/v2.56.0.windows.1/MinGit-2.56.0-64-bit.zip"
$GitSha = "064b440ff870ed5198527e8f3a92cdf5bd2fd0fedf5e718af95e3fdaddeff718"
$MinOvladac = 580
$MinVramGB = 12
$MinMistoGB = 25
$MinMistoExGB = 15

if (-not $Root) { $Root = $env:POCKETCOMFY_ROOT }
if (-not $Verze) { $Verze = if ($env:POCKETCOMFY_VERZE) { $env:POCKETCOMFY_VERZE } elseif ($env:POCKETCOMFY_VETEV) { $env:POCKETCOMFY_VETEV } else { $PripnutaVerze } }
if (-not $ExistujiciComfy) { $ExistujiciComfy = $env:POCKETCOMFY_COMFYUI }
if (-not $Python) { $Python = $env:POCKETCOMFY_PYTHON }
if (-not $ComfyAdresa) { $ComfyAdresa = $env:POCKETCOMFY_COMFY_ADRESA }
if (-not $ExistujiciComfy -and $Root -and (Test-Path (Join-Path $Root "instalace.json"))) {
    try {
        $drive = Get-Content (Join-Path $Root "instalace.json") -Raw -Encoding UTF8 | ConvertFrom-Json
        if ($drive.rezim -eq "existujici" -and $drive.comfyui_dir) { $ExistujiciComfy = $drive.comfyui_dir; if (-not $Python -and $drive.python) { $Python = $drive.python } }
    } catch {}
}
if (-not $Jazyk) { $Jazyk = $(if ((Get-Culture).TwoLetterISOLanguageName -in @("cs", "sk")) { "cs" } else { "en" }) }
function T($cs, $en) { if ($script:Jazyk -eq "en") { return $en } else { return $cs } }
function Otazka($cs, $en, $vychozi = "") {
    $t = T $cs $en
    if ($vychozi) { $t += " [$vychozi]" }
    $o = Read-Host $t
    if ($null -eq $o) { $o = "" }
    $o = $o.Trim().Trim('"')
    if (-not $o) { return $vychozi }
    return $o
}
$pruvodce = (-not $BezDotazu -and -not $Nasucho -and -not $Root -and -not $ExistujiciComfy -and [Environment]::UserInteractive)
if ($pruvodce) {
    Write-Host ""
    Write-Host "PocketComfy — instalace na PC / install on PC" -ForegroundColor Green
    $j = Otazka "Jazyk / Language: 1 = čeština, 2 = English" "Jazyk / Language: 1 = čeština, 2 = English" $(if ($Jazyk -eq "en") { "2" } else { "1" })
    $Jazyk = $(if ($j -eq "2" -or $j -match '^en') { "en" } else { "cs" })
    Write-Host ""
    Write-Host (T "Režim instalace:" "Install mode:")
    Write-Host (T "  1 = nemám ComfyUI — nainstaluj vše (ComfyUI, Python, uzly, modely podle karet)  [doporučeno]" "  1 = I don't have ComfyUI — install everything (ComfyUI, Python, nodes, models per card)  [recommended]")
    Write-Host (T "  2 = mám vlastní ComfyUI — použij ho (nic v něm nepřeinstaluji, jen doplním chybějící uzly)" "  2 = I have my own ComfyUI — use it (nothing is reinstalled, only missing nodes are added)")
    $r = Otazka "Volba" "Choice" "1"
    if ($r -eq "2") {
        while ($true) {
            $c = Otazka "Složka tvého ComfyUI (ta, kde leží main.py)" "Your ComfyUI folder (the one containing main.py)"
            if ($c -and ((Test-Path (Join-Path $c "main.py")) -or (Test-Path (Join-Path $c "ComfyUI\main.py")))) { $ExistujiciComfy = $c; break }
            Write-Host (T "   Tam main.py není, zkus to znovu." "   No main.py there, try again.") -ForegroundColor Yellow
        }
        $py = Otazka "Python tvého ComfyUI (Enter = najdu sám)" "Python of your ComfyUI (Enter = detect)" ""
        if ($py) { $Python = $py }
    }
    $disk = Get-PSDrive -PSProvider FileSystem | Where-Object { $_.Free -gt 0 -and $_.Root -match '^[A-Z]:\\$' } | Sort-Object Free -Descending | Select-Object -First 1
    $Root = Otazka "Složka pro PocketComfy" "Folder for PocketComfy" (Join-Path $disk.Root "PocketComfy")
    Write-Host ""
    Write-Host (T "Shrnutí:" "Summary:")
    Write-Host ("  " + (T "režim" "mode") + ": " + $(if ($ExistujiciComfy) { (T "existující ComfyUI " "existing ComfyUI ") + $ExistujiciComfy } else { T "nové ComfyUI" "new ComfyUI" }))
    Write-Host ("  " + (T "složka" "folder") + ": $Root")
    $ok = Otazka "Pokračovat? (a/n)" "Continue? (y/n)" $(T "a" "y")
    if ($ok -notmatch '^(a|y|ano|yes)$') { Write-Host (T "Instalace zrušena." "Install cancelled."); return }
}
$Ex = [bool]$ExistujiciComfy

function Krok($t) { Write-Host ""; Write-Host "== $t" -ForegroundColor Cyan }
function Info($t) { Write-Host "   $t" }
function Varuj($t) { Write-Host "   POZOR: $t" -ForegroundColor Yellow }
function Konec($t) { Write-Host ""; Write-Host "INSTALACE ZASTAVENA: $t" -ForegroundColor Red; throw $t }
function Nativ($exe, [string[]]$argv) {
    $ErrorActionPreference = "Continue"
    $v = & $exe @argv 2>$null
    $script:Kod = $LASTEXITCODE
    return $v
}

function Klonuj($cil) {
    & git clone --quiet --depth 1 --filter=blob:none --sparse --branch $Verze $RepoUrl $cil
    if ($LASTEXITCODE) { Konec "git clone $RepoUrl ($Verze) selhal (kód $LASTEXITCODE) — zkontroluj připojení a jestli vydání $Verze existuje" }
    & git -C $cil sparse-checkout set pc server
    if ($LASTEXITCODE) { Konec "git sparse-checkout v $cil selhal (kód $LASTEXITCODE)" }
}
function Stahni($url, $cil, $sha) {
    Info "stahuji $url"
    Invoke-WebRequest -Uri $url -OutFile $cil -UseBasicParsing
    if ($sha) {
        $h = (Get-FileHash $cil -Algorithm SHA256).Hash.ToLower()
        if ($h -ne $sha) { Remove-Item $cil -Force; Konec "kontrolní součet nesedí ($url): $h" }
    }
}

if (-not $Root) {
    $disk = Get-PSDrive -PSProvider FileSystem | Where-Object { $_.Free -gt 0 -and $_.Root -match '^[A-Z]:\\$' } |
        Sort-Object Free -Descending | Select-Object -First 1
    $Root = Join-Path $disk.Root "PocketComfy"
}
Write-Host "PocketComfy — $(T 'instalace do' 'installing to') $Root, verze $Verze$(if ($Ex) { ", s existujícím ComfyUI $ExistujiciComfy" })$(if ($Nasucho) { ' — SUCHÝ BĚH (nic se neinstaluje)' })" -ForegroundColor Green
if ($Ex -and -not (Test-Path $ExistujiciComfy)) { Konec "složka ComfyUI '$ExistujiciComfy' neexistuje. Zadej -ExistujiciComfy <složka, kde leží main.py>." }
if (-not $Ex -and -not (Test-Path (Join-Path $Root "instalace.json")) -and -not (Test-Path (Join-Path $Root "env"))) {
    Info "Instaluji vlastní ComfyUI. Jestli už ComfyUI na počítači máš a chceš použít to své, zastav instalaci (Ctrl+C)"
    Info "a spusť ji s parametrem:  -ExistujiciComfy <složka tvého ComfyUI>   (podrobně README, oddíl 'Mám už ComfyUI')."
}

Krok (T "1/6 kontrola počítače" "1/6 checking the computer")
if (-not [Environment]::Is64BitOperatingSystem) { Konec "potřeba 64bitová Windows" }
$build = [Environment]::OSVersion.Version.Build
Info "Windows build $build"
if ($build -lt 19041) { Konec "potřeba Windows 10 verze 2004 a novější nebo Windows 11" }
$smi = Get-Command nvidia-smi -ErrorAction SilentlyContinue
if (-not $smi) { $c = "C:\Windows\System32\nvidia-smi.exe"; if (Test-Path $c) { $smi = $c } else { $smi = $null } } else { $smi = $smi.Source }
if (-not $smi) {
    if ($BezKontroly) { Varuj "nvidia-smi nenalezen (pokračuji, -BezKontroly)" }
    else { Konec "nenašel jsem grafiku NVIDIA (nvidia-smi). Nainstaluj ovladač z nvidia.com/drivers a spusť instalaci znovu." }
} else {
    $radky = Nativ $smi @("--query-gpu=name,driver_version,memory.total", "--format=csv,noheader,nounits")
    $g = ("" + ($radky | Select-Object -First 1)) -split ',\s*'
    if ($script:Kod -ne 0 -or $g.Count -lt 3) {
        if ($BezKontroly) { Varuj "nvidia-smi neodpověděl (kód $($script:Kod)) — pokračuji, -BezKontroly" }
        else { Konec "nvidia-smi neodpověděl (kód $($script:Kod)) — ovladač grafiky NVIDIA nefunguje. Přeinstaluj ho z nvidia.com/drivers." }
    } else {
        $ovladac = [double]($g[1].Split('.')[0]); $vramGB = [math]::Round([double]$g[2] / 1024, 1)
        Info "grafika $($g[0]), ovladač $($g[1]), $vramGB GB VRAM"
        if ($ovladac -lt $MinOvladac) {
            if ($Ex) { Varuj "ovladač NVIDIA $($g[1]) je starší než $MinOvladac, se kterým je server zkoušený (tvoje ComfyUI s ním zjevně běží, neměním nic)" }
            elseif (-not $BezKontroly) { Konec "ovladač NVIDIA $($g[1]) je starý — potřeba $MinOvladac nebo novější (nvidia.com/drivers)" }
        }
        if ($vramGB -lt $MinVramGB) { Varuj "grafika má jen $vramGB GB — video karty (H3, Wan) potřebují 16 GB, obrázky půjdou" }
    }
}
if (-not $Nasucho) { New-Item -ItemType Directory -Force $Root | Out-Null }
$volno = [math]::Round((Get-PSDrive ($Root.Substring(0, 1))).Free / 1GB)
$minimum = $(if ($Ex) { $MinMistoExGB } else { $MinMistoGB })
Info "volné místo na disku $($Root.Substring(0, 2)) $volno GB (program potřebuje aspoň $minimum GB; modely spočítá krok 4 přesně)"
if ($volno -lt $minimum) {
    $zprava = "na disku $($Root.Substring(0, 2)) je $volno GB volných, program potřebuje aspoň $minimum GB (a k tomu místo na modely). Zadej -Root na jiný disk."
    if ($BezKontroly -or $Nasucho) { Varuj $zprava } else { Konec $zprava }
}

Krok (T "2/6 nástroje (Python 3.12, git)" "2/6 tools (Python 3.12, git)")
$Tools = Join-Path $Root "tools"
$Tmp = Join-Path $Root "tmp"
$PythonExe = ""
$potrebaPython = -not ($Ex -and $BezHiggs)
$git = Get-Command git -ErrorAction SilentlyContinue
if ($Nasucho) {
    if ($potrebaPython) { Info "[plán] stáhnout uv (správce Pythonu) a Python 3.12 do $Tools (≈ 0,2 GB)$(if ($Ex) { ' — jen pro oddělené prostředí hlasů Higgs; tvého ComfyUI se netýká' })" }
    else { Info "[plán] vlastní Python není potřeba (-ExistujiciComfy a -BezHiggs)" }
    if ($git) { Info "git: $($git.Source) (systémový)" } else { Info "[plán] stáhnout MinGit do $Tools\git (git v systému není)" }
} else {
    New-Item -ItemType Directory -Force $Tools | Out-Null
    New-Item -ItemType Directory -Force $Tmp | Out-Null
    if ($potrebaPython) {
        $Uv = Join-Path $Tools "uv\uv.exe"
        if (-not (Test-Path $Uv)) {
            $zip = Join-Path $Tmp "uv.zip"; Stahni $UvUrl $zip $UvSha
            Expand-Archive $zip (Join-Path $Tools "uv") -Force; Remove-Item $zip -Force
        }
        $env:UV_PYTHON_INSTALL_DIR = Join-Path $Tools "python"
        $env:UV_CACHE_DIR = Join-Path $Tmp "uv-cache"
        $env:UV_NO_MODIFY_PATH = "1"
        & $Uv python install 3.12 --quiet
        if ($LASTEXITCODE -ne 0) { Konec "uv python install 3.12 selhal (kód $LASTEXITCODE) — zkontroluj připojení a spusť instalaci znovu" }
        $PythonExe = "" + (Nativ $Uv @("python", "find", "3.12", "--no-project") | Select-Object -First 1)
        if (-not $PythonExe -or -not (Test-Path $PythonExe)) { Konec "Python 3.12 od uv nenalezen" }
        Info "python: $PythonExe"
    } else { Info "vlastní Python není potřeba (-ExistujiciComfy a -BezHiggs)" }
    if ($git) { Info "git: $($git.Source) (systémový)" }
    else {
        $GitDir = Join-Path $Tools "git"
        if (-not (Test-Path (Join-Path $GitDir "cmd\git.exe"))) {
            $zip = Join-Path $Tmp "mingit.zip"; Stahni $GitUrl $zip $GitSha
            Expand-Archive $zip $GitDir -Force; Remove-Item $zip -Force
        }
        $env:PATH = (Join-Path $GitDir "cmd") + ";" + $env:PATH
        Info "git: $(Join-Path $GitDir 'cmd\git.exe') (MinGit)"
    }
}

Krok (T "3/6 zdroj PocketComfy ($Verze)" "3/6 PocketComfy source ($Verze)")
$docasnyZdroj = $null
if ($Zdroj) {
    $Server = (Resolve-Path $Zdroj).Path
    Info "použiji stažené repo $Server (verzi nepřepínám)"
} else {
    $Server = Join-Path $Root "server"
    $mam = Test-Path (Join-Path $Server ".git")
    if ($Nasucho -and -not $mam) {
        if (-not $git) { Konec "suchý běh potřebuje git v systému (nebo -Zdroj <složka se staženým repem>)" }
        $docasnyZdroj = Join-Path ([IO.Path]::GetTempPath()) ("pocketcomfy-nasucho-" + [Guid]::NewGuid().ToString("N").Substring(0, 8))
        $Server = $docasnyZdroj
        Info "suchý běh: stahuji jen instalátor do $docasnyZdroj (po výpisu plánu se smaže)"
        Klonuj $Server
    } elseif ($Nasucho) {
        Info "[plán] aktualizovat $Server na $Verze (teď je na $(& git -C $Server rev-parse --short HEAD)); plán počítám ze stávající verze"
    } elseif ($mam) {
        Info "repo už je v $Server — přepínám na $Verze"
        & git -C $Server sparse-checkout set pc server
        & git -C $Server fetch --quiet --depth 1 origin $Verze
        if ($LASTEXITCODE) { Konec "git fetch $Verze selhal (kód $LASTEXITCODE) — zkontroluj připojení a jestli vydání $Verze existuje" }
        & git -C $Server checkout --quiet --detach FETCH_HEAD
        if ($LASTEXITCODE) { Varuj "v $Server jsou místní změny, které brání přepnutí — zůstává stávající verze" }
    } else {
        if (Test-Path $Server) { Remove-Item -Recurse -Force $Server }
        Klonuj $Server
    }
    if (-not $Nasucho -or $docasnyZdroj) { Info "repo: $Server ($(& git -C $Server rev-parse --short HEAD), $Verze)" }
}
$PcDir = Join-Path $Server "pc"
if (-not (Test-Path (Join-Path $PcDir "install\install.ps1"))) { $PcDir = $Server }
$Install = Join-Path $PcDir "install\install.ps1"
if (-not (Test-Path $Install)) { Konec "v $Server není pc\install\install.ps1" }

Krok $(if ($Ex) { T "4/6 instalace (chybějící uzly, jádro, web)" "4/6 install (missing nodes, core, web)" } else { T "4/6 instalace (Python balíčky, ComfyUI, uzly, jádro, web) — trvá 20–60 min podle připojení" "4/6 install (Python packages, ComfyUI, nodes, core, web) — takes 20–60 min depending on the connection" })
$argv = @{ Root = $Root; ServerPort = $ServerPort; BezProhlizece = $true }
if ($PythonExe) { $argv["PythonExe"] = $PythonExe }
if ($BezHiggs) { $argv["BezHiggs"] = $true }
if ($ArtefaktyZip) { $argv["ArtefaktyZip"] = (Resolve-Path $ArtefaktyZip).Path }
if ($Ex) { $argv["ExistujiciComfy"] = $ExistujiciComfy }
if ($Python) { $argv["Python"] = $Python }
if ($ComfyAdresa) { $argv["ComfyAdresa"] = $ComfyAdresa }
if ($NespoustetComfy) { $argv["NespoustetComfy"] = $true }
if ($Karty) { $argv["Karty"] = $Karty }
if ($Nasucho) { $argv["Nasucho"] = $true }
if ($BezKontroly) { $argv["BezKontrolyMista"] = $true }
if ($Modely -ne "web") { $argv["Modely"] = $Modely }
if ($SouhlasLicence) { $argv["SouhlasLicence"] = $true }
$zna = (Get-Command $Install).Parameters
$nezna = @($argv.Keys | Where-Object { -not $zna.ContainsKey($_) })
foreach ($n in $nezna) {
    if ($n -eq "BezKontrolyMista") { $argv.Remove($n); continue }
    if ($docasnyZdroj) { Remove-Item -Recurse -Force $docasnyZdroj -ErrorAction SilentlyContinue }
    Konec "vydání $Verze ještě neumí parametr -$n (režim s existujícím ComfyUI, suchý běh a výběr karet přibyly později). Počkej na novější vydání, nebo spusť instalaci s -Verze main (vývojová verze)."
}
try { & $Install @argv }
finally { if ($docasnyZdroj) { Set-Location $env:TEMP; Remove-Item -Recurse -Force $docasnyZdroj -ErrorAction SilentlyContinue } }
if ($Nasucho) {
    Krok "suchý běh skončil — nic se nenainstalovalo"
    Info "Další kroky ostré instalace by byly: automatické spouštění serveru po přihlášení (naplánovaná úloha 'PocketComfy Server')"
    Info "a otevření webu http://127.0.0.1:$ServerPort na stránce Modely."
    return
}

Krok (T "5/6 spuštění serveru" "5/6 starting the server")
$Autostart = Join-Path $PcDir "install\autostart.ps1"
$ts = @("C:\Program Files\Tailscale\tailscale.exe", "$env:LOCALAPPDATA\Tailscale\tailscale.exe") | Where-Object { Test-Path $_ } | Select-Object -First 1
if ($BezAutostartu) {
    Info "autostart přeskočen (-BezAutostartu); příkaz pro ruční spuštění je v souhrnu instalace výš"
} else {
    $a = @{ Root = $Root; Spustit = $true }
    if ($ts) { $a["Tailscale"] = $true }
    & $Autostart @a
}

Krok (T "6/6 hotovo" "6/6 done")
$adresy = @()
if ($ts) { $ip = "" + (Nativ $ts @("ip", "-4") | Select-Object -First 1); if ($ip) { $adresy += "http://${ip}:$ServerPort" } }
Write-Host ""
Write-Host (T "PocketComfy je nainstalovaný. Co dál:" "PocketComfy is installed. Next steps:") -ForegroundColor Green
Info ((T "1) Web na tomto PC:  " "1) Web on this PC:  ") + "http://127.0.0.1:$ServerPort" + (T "  (stejné karty jako appka; server se sám spouští po přihlášení do Windows)" "  (same cards as the app; the server starts by itself after you sign in to Windows)"))
Info (T "2) Modely: na stránce Modely vyber karty, které chceš používat; stáhnou se na pozadí. Co chybí, si appka i web stáhnou samy při prvním použití karty." "2) Models: on the Models page pick the cards you want; they download in the background. Anything missing is downloaded by the app and the web the first time you use a card.")
Info (T "3) Appka pro Android: https://github.com/Promptlab37/PocketComfy/releases/latest (soubor .apk otevři v telefonu)." "3) Android app: https://github.com/Promptlab37/PocketComfy/releases/latest (open the .apk file on the phone).")
if ($adresy) {
    Info (T "4) V appce vlož do Nastavení → Server ComfyUI tuto adresu (Tailscale, funguje doma i na cestách):" "4) In the app, paste this address into Settings → ComfyUI server (Tailscale, works at home and on the go):")
    $adresy | ForEach-Object { Info "     $_" }
    Info (T "   V telefonu musí běžet Tailscale přihlášený stejným účtem jako tento počítač." "   Tailscale must run on the phone, signed in with the same account as this PC.")
} else {
    Info (T "4) Připojení telefonu: nainstaluj Tailscale (https://tailscale.com/download) na tento počítač i do telefonu, na obou se přihlas stejným účtem a spusť:" "4) Connecting the phone: install Tailscale (https://tailscale.com/download) on this PC and on the phone, sign in with the same account on both and run:")
    Info "     powershell -ExecutionPolicy Bypass -File `"$Autostart`" -Root `"$Root`" -Tailscale"
    Info (T "   Adresu pro appku pak najdeš ve webu v Nastavení." "   Then you will find the address for the app in the web under Settings.")
}
if (Test-Path (Join-Path $Root "instalace-souhrn.txt")) { Info ((T "Co se nainstalovalo, co se přeskočilo a proč: " "What was installed, what was skipped and why: ") + "$Root\instalace-souhrn.txt") }
if (-not $BezProhlizece -and -not $BezAutostartu) { Start-Process "http://127.0.0.1:$ServerPort/sprava-modelu" }
