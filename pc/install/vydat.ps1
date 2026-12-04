<#
Vydání serveru pro ostatní (jen vývojář — potřebuje repo appky).

  powershell -ExecutionPolicy Bypass -File install\vydat.ps1 [-AppRepo <repo appky>] [-BezSestaveni] [-Nahrat]

1. install\sestav_artefakty.ps1 (JAR jádra + zdroje z repa appky, web z webui\) — s -BezSestaveni se vezme stávající artefakty\
2. zip artefakty\ (bez logů sestavení) → dist\pocketcomfy-artefakty-<verze appky>.zip
3. manifest\artefakty.json: verze, soubor, url na vydání v<SERVER_VERZE> tohoto repa, sha256, velikost
   (instalátor podle něj artefakty stáhne a ověří — krok 9 install.ps1)
4. s -Nahrat: `gh release create v<SERVER_VERZE>` se zipem (nebo `gh release upload --clobber`, když vydání už je).
   Commit manifest\artefakty.json a push musí být PŘED nahráním — vydání se váže na commit.
#>
param(
    [string]$AppRepo = "",
    [switch]$BezSestaveni,
    [switch]$Nahrat,
    [string]$GhRepo = "Promptlab37/PocketComfy"
)
$ErrorActionPreference = "Stop"
$Repo = Split-Path -Parent $PSScriptRoot
$Art = Join-Path $Repo "artefakty"

$manCesta = Join-Path $Repo "manifest\artefakty.json"
if ($Nahrat -and (Test-Path $manCesta)) {
    $mm = Get-Content $manCesta -Raw -Encoding UTF8 | ConvertFrom-Json
    $hotovy = Join-Path $Repo "dist\$($mm.soubor)"
    if ((Test-Path $hotovy) -and (Get-FileHash $hotovy -Algorithm SHA256).Hash.ToLower() -eq $mm.sha256) {
        $ErrorActionPreference = "Continue"
        & cmd /c "gh release view $($mm.vydani) -R $GhRepo >nul 2>&1"
        if ($LASTEXITCODE -eq 0) { & gh release upload $mm.vydani $hotovy -R $GhRepo --clobber }
        else { & gh release create $mm.vydani $hotovy -R $GhRepo --title "PocketComfy Server $($mm.vydani)" --notes "Jádro a web $($mm.verze). SHA-256 zipu: $($mm.sha256)" }
        if ($LASTEXITCODE -ne 0) { throw "gh release selhal ($LASTEXITCODE)" }
        Write-Host "nahráno: $($mm.vydani) ($GhRepo), $hotovy"
        exit 0
    }
    throw "dist\$($mm.soubor) chybí nebo nesedí sha z manifestu — spusť nejdřív vydat.ps1 bez -Nahrat a commitni manifest"
}

if (-not $BezSestaveni) {
    $a = @{}; if ($AppRepo) { $a["AppRepo"] = $AppRepo }
    & (Join-Path $PSScriptRoot "sestav_artefakty.ps1") @a
}
foreach ($f in @("pocketcomfy-core-server.jar", "VERZE", "zdroje", "web\index.html")) {
    if (-not (Test-Path (Join-Path $Art $f))) { throw "artefakty\$f chybí — sestav je (bez -BezSestaveni)" }
}
$verze = (Get-Content (Join-Path $Art "VERZE") -Raw).Trim()
$m = [regex]::Match((Get-Content (Join-Path $Repo "launcher\pocketcomfy_server.py") -Raw -Encoding UTF8), 'SERVER_VERZE\s*=\s*"([^"]+)"')
if (-not $m.Success) { throw "SERVER_VERZE v launcher\pocketcomfy_server.py nenalezena" }
$tag = "v" + $m.Groups[1].Value

$dist = Join-Path $Repo "dist"; New-Item -ItemType Directory -Force $dist | Out-Null
$soubor = "pocketcomfy-artefakty-$verze.zip"; $zip = Join-Path $dist $soubor
$stage = Join-Path $dist "_zip"; if (Test-Path $stage) { Remove-Item -Recurse -Force $stage }
New-Item -ItemType Directory -Force $stage | Out-Null
foreach ($f in @("pocketcomfy-core-server.jar", "VERZE", "ZDROJ.txt", "zdroje", "web")) {
    if (Test-Path (Join-Path $Art $f)) { Copy-Item -Recurse (Join-Path $Art $f) (Join-Path $stage $f) }
}
if (Test-Path $zip) { Remove-Item $zip -Force }
Compress-Archive -Path (Join-Path $stage "*") -DestinationPath $zip
Remove-Item -Recurse -Force $stage
$sha = (Get-FileHash $zip -Algorithm SHA256).Hash.ToLower()
$vel = (Get-Item $zip).Length
$man = [ordered]@{
    verze = $verze
    soubor = $soubor
    url = "https://github.com/$GhRepo/releases/download/$tag/$soubor"
    sha256 = $sha
    velikost = $vel
    vydani = $tag
}
[IO.File]::WriteAllText((Join-Path $Repo "manifest\artefakty.json"), ($man | ConvertTo-Json) + "`n", (New-Object Text.UTF8Encoding($false)))
Write-Host ("artefakty {0}: {1} ({2:N1} MB), sha256 {3}" -f $verze, $zip, ($vel / 1MB), $sha)
Write-Host "manifest\artefakty.json → $($man.url)"
$boot = Join-Path $PSScriptRoot "bootstrap.ps1"
$bt = [IO.File]::ReadAllText($boot)
$bn = [regex]::Replace($bt, '(\$PripnutaVerze\s*=\s*")[^"]+(")', ('${1}' + $tag + '${2}'))
if ($bn -ne $bt) { [IO.File]::WriteAllText($boot, $bn, (New-Object Text.UTF8Encoding($true))); Write-Host "bootstrap.ps1: připnutá verze → $tag" }
elseif ($bt -notmatch [regex]::Escape("`$PripnutaVerze = `"$tag`"")) { throw "v bootstrap.ps1 jsem nenašel `$PripnutaVerze — připnutou verzi přepiš ručně na $tag" }
Write-Host "dál: commit + push manifest\artefakty.json a install\bootstrap.ps1, pak vydat.ps1 -Nahrat (značka $tag musí ukazovat na tento commit)"
