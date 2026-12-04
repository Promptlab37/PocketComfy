<#
Sestavení artefaktů jádra a webu pro instalátor (fáze 2).

  powershell -ExecutionPolicy Bypass -File install\sestav_artefakty.ps1 -AppRepo C:\...\H3VideoApp_wt605 [-Vetev nakreslit-sb-605]
                                     [-JavaHome "C:\Program Files\Android\Android Studio\jbr"] [-BezJadra] [-BezWebu]

Z repa appky (moduly core/ a server/) sestaví `gradlew -q :server:serverJar` a z webui/ `npm ci && npm run build`.
Výsledek do artefakty\ (mimo git):
  artefakty\pocketcomfy-core-server.jar   služba jádra (fat JAR, JDK 17+)
  artefakty\zdroje\*.json, *.txt           kopie app\src\main\res\raw — šablony grafů a systémové prompty, které jádro čte
  artefakty\web\                           webui\dist (statický web)
  artefakty\VERZE                          versionName appky (jádro hlásí tutéž verzi v /status)
  artefakty\ZDROJ.txt                      větev + commit appky, čas sestavení
Gradle se NIKDY nezastavuje (`gradlew --stop` by shodil daemon jiným běžícím buildům). Větev repa se nepřepíná —
když je jiná než -Vetev, jen se to vypíše.
#>
param(
    [string]$AppRepo = "",
    [string]$Vetev = "",
    [string]$JavaHome = "C:\Program Files\Android\Android Studio\jbr",
    [switch]$BezJadra,
    [switch]$BezWebu
)
$ErrorActionPreference = "Stop"
$Repo = Split-Path -Parent $PSScriptRoot
$Art = Join-Path $Repo "artefakty"
New-Item -ItemType Directory -Force $Art | Out-Null
$Log = Join-Path $Art "sestaveni.log"
function Zapis($t) { $r = "{0:yyyy-MM-dd HH:mm:ss}  {1}" -f (Get-Date), $t; Write-Host $r; Add-Content -Path $Log -Value $r -Encoding utf8 }
function Cekej($p) { $null = $p.Handle; $p.WaitForExit(); return $p }
function Spust($exe, [string[]]$argv, $cwd, $logNazev) {
    $o = Join-Path $Art "$logNazev.out.log"; $e = Join-Path $Art "$logNazev.err.log"
    $p = Cekej (Start-Process -FilePath $exe -ArgumentList $argv -PassThru -NoNewWindow -WorkingDirectory $cwd -RedirectStandardOutput $o -RedirectStandardError $e)
    return $p.ExitCode
}
function Vystup($exe, [string[]]$argv, $cwd) {
    $o = [IO.Path]::GetTempFileName(); $e = [IO.Path]::GetTempFileName()
    $p = Cekej (Start-Process -FilePath $exe -ArgumentList $argv -PassThru -NoNewWindow -WorkingDirectory $cwd -RedirectStandardOutput $o -RedirectStandardError $e)
    $t = Get-Content $o -Raw -ErrorAction SilentlyContinue; Remove-Item $o, $e -Force -ErrorAction SilentlyContinue
    if ($p.ExitCode -ne 0 -or -not $t) { return "" }
    return $t.Trim()
}
function MB($cesta) { if (Test-Path $cesta) { "{0:N1} MB" -f ((Get-ChildItem $cesta -Recurse -File | Measure-Object Length -Sum).Sum / 1MB) } else { "—" } }

if (-not $AppRepo) {
    $kand = Split-Path -Parent $Repo
    if (Test-Path (Join-Path $kand "gradlew.bat")) { $AppRepo = $kand } else { throw "Zadej -AppRepo <repo appky s moduly core/ a server/>" }
}
if (-not (Test-Path (Join-Path $AppRepo "server\build.gradle.kts"))) { throw "V $AppRepo není modul server/ (server\build.gradle.kts)" }
Zapis "== sestavení artefaktů z $AppRepo do $Art"

$aktualni = Vystup "git" @("rev-parse", "--abbrev-ref", "HEAD") $AppRepo
$commit = Vystup "git" @("rev-parse", "--short", "HEAD") $AppRepo
if ($Vetev -and $aktualni -and $aktualni -ne $Vetev) { Zapis "POZOR: repo appky je na větvi '$aktualni', čekal jsem '$Vetev' — nepřepínám, stavím z aktuální." }
$verze = ""
$m = [regex]::Match((Get-Content (Join-Path $AppRepo "app\build.gradle.kts") -Raw), 'versionName\s*=\s*"([^"]+)"')
if ($m.Success) { $verze = $m.Groups[1].Value }
if (-not $verze) { throw "versionName v app\build.gradle.kts nenalezen" }
Zapis "appka $verze, větev $aktualni, commit $commit"

if (-not $BezJadra) {
    if (-not (Test-Path (Join-Path $JavaHome "bin\java.exe"))) { throw "JAVA_HOME pro Gradle neexistuje: $JavaHome (zadej -JavaHome)" }
    $env:JAVA_HOME = $JavaHome
    Zapis "gradlew -q :server:serverJar (JAVA_HOME=$JavaHome) — může trvat minuty"
    $rc = Spust (Join-Path $AppRepo "gradlew.bat") @("-q", "--max-workers=4", ":server:serverJar") $AppRepo "gradle"
    if ($rc) { throw "Gradle selhal (kód $rc) — viz $Art\gradle.err.log" }
    $jar = Join-Path $AppRepo "server\build\libs\pocketcomfy-core-server.jar"
    if (-not (Test-Path $jar)) { throw "JAR nevznikl: $jar" }
    Copy-Item $jar (Join-Path $Art "pocketcomfy-core-server.jar") -Force
    Zapis "JAR: $(MB (Join-Path $Art 'pocketcomfy-core-server.jar'))"

    $zdr = Join-Path $Art "zdroje"
    if (Test-Path $zdr) { Remove-Item -Recurse -Force $zdr }
    New-Item -ItemType Directory -Force $zdr | Out-Null
    $raw = Join-Path $AppRepo "app\src\main\res\raw"
    $soubory = Get-ChildItem $raw -File | Where-Object { $_.Extension -in @(".json", ".txt") }
    $soubory | Copy-Item -Destination $zdr
    Zapis "zdroje: $($soubory.Count) souborů ($(MB $zdr))"
}

if (-not $BezWebu) {
    $webui = Join-Path $Repo "webui"
    $npm = Get-Command "npm.cmd" -ErrorAction SilentlyContinue
    if (-not $npm) { throw "npm.cmd není v PATH — nainstaluj Node.js (web se staví přes npm ci && npm run build)" }
    Zapis "npm ci (webui)"
    $rc = Spust $npm.Source @("ci", "--no-audit", "--no-fund") $webui "npm-ci"
    if ($rc) { throw "npm ci selhal (kód $rc) — viz $Art\npm-ci.err.log" }
    Zapis "npm run build (tsc + vite)"
    $rc = Spust $npm.Source @("run", "build") $webui "npm-build"
    if ($rc) { throw "npm run build selhal (kód $rc) — viz $Art\npm-build.err.log" }
    $dist = Join-Path $webui "dist"
    if (-not (Test-Path (Join-Path $dist "index.html"))) { throw "webui\dist\index.html nevznikl" }
    $web = Join-Path $Art "web"
    if (Test-Path $web) { Remove-Item -Recurse -Force $web }
    Copy-Item -Recurse $dist $web
    Zapis "web: $(MB $web) ($((Get-ChildItem $web -Recurse -File).Count) souborů)"
}

$bezBom = New-Object Text.UTF8Encoding($false)
[IO.File]::WriteAllText((Join-Path $Art "VERZE"), $verze, $bezBom)
[IO.File]::WriteAllText((Join-Path $Art "ZDROJ.txt"), ("appka {0}, větev {1}, commit {2}, sestaveno {3:yyyy-MM-dd HH:mm}`n" -f $verze, $aktualni, $commit, (Get-Date)), $bezBom)
Zapis "== HOTOVO: artefakty\ (VERZE $verze). Dál: install.ps1 -JenJadro -Root <Root>"
