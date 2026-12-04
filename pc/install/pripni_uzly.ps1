<#
Doplní do manifest\custom_nodes.json chybějící commity balíků uzlů podle existující instalace ComfyUI (jen vývojář).

  powershell -ExecutionPolicy Bypass -File install\pripni_uzly.ps1 -CustomNodes D:\ComfyUI\custom_nodes [-Zapsat] [-Vsechny]

Z instalace jen ČTE: u každého balíku s vlastní složkou .git spustí `git rev-parse HEAD` (a `git status --porcelain`
kvůli upozornění na místní změny). Nic v ní nemění.
  bez -Zapsat  jen vypíše, co by doplnil
  -Zapsat      zapíše commity do manifest\custom_nodes.json (mění se jen řádky "commit"; zbytek souboru zůstává bajt po bajtu)
  -Vsechny     porovná i balíky, které commit už mají, a vypíše rozdíly (nepřepisuje je)
Balík nainstalovaný bez gitu (ComfyUI Manager ze zipu / z registru) commit nemá — zůstane bez připnutí a skript ho vypíše;
připnout ho jde jen ručně (zjistit verzi v Manageru a dohledat commit v repu autora).
#>
param(
    [Parameter(Mandatory = $true)][string]$CustomNodes,
    [switch]$Zapsat,
    [switch]$Vsechny
)
$ErrorActionPreference = "Stop"
$Repo = Split-Path -Parent $PSScriptRoot
$ManCesta = Join-Path $Repo "manifest\custom_nodes.json"
if (-not (Test-Path $CustomNodes)) { throw "Složka $CustomNodes neexistuje." }

function Program($exe, [string[]]$argv) {
    $psi = New-Object System.Diagnostics.ProcessStartInfo
    $psi.FileName = $exe
    $psi.Arguments = (@($argv | ForEach-Object { if ($_ -match '[\s"]') { '"' + ($_ -replace '"', '\"') + '"' } else { $_ } }) -join ' ')
    $psi.UseShellExecute = $false; $psi.RedirectStandardOutput = $true; $psi.RedirectStandardError = $true; $psi.CreateNoWindow = $true
    $psi.WorkingDirectory = $PSScriptRoot
    try { $p = [System.Diagnostics.Process]::Start($psi) } catch { return @{ Kod = -1; Out = ""; Err = "$_" } }
    $errUloha = $p.StandardError.ReadToEndAsync()
    $out = $p.StandardOutput.ReadToEnd()
    $p.WaitForExit()
    return @{ Kod = $p.ExitCode; Out = ("" + $out).Trim(); Err = ("" + $errUloha.Result).Trim() }
}

$text = [IO.File]::ReadAllText($ManCesta, (New-Object Text.UTF8Encoding($false)))
$uzly = $text | ConvertFrom-Json
$doplnit = @{}; $verzeManager = @{}; $bezGitu = @(); $chybi = @(); $jine = @(); $zmeny = @()
foreach ($u in $uzly) {
    if ($u.zdroj -ne "git") { continue }
    if ($u.commit -and -not $Vsechny) { continue }
    $slozka = Join-Path $CustomNodes $u.nazev
    if (-not (Test-Path $slozka)) { if (-not $u.commit) { $chybi += $u.nazev }; continue }
    if (-not (Test-Path (Join-Path $slozka ".git"))) {
        if (-not $u.commit) {
            $ver = ""
            $pp = Join-Path $slozka "pyproject.toml"
            if (Test-Path $pp) {
                $mm = [regex]::Match((Get-Content $pp -Raw -Encoding UTF8), '(?m)^\s*version\s*=\s*"([^"\\]+)"')
                if ($mm.Success) { $ver = " (verze v pyproject.toml: $($mm.Groups[1].Value))"; if (-not $u.verze_manager) { $verzeManager[$u.nazev] = $mm.Groups[1].Value } }
            }
            $bezGitu += "$($u.nazev)$ver"
        }
        continue
    }
    $v = Program "git" @("-C", $slozka, "rev-parse", "HEAD")
    if ($v.Kod -ne 0 -or $v.Out -notmatch '^[0-9a-f]{40}$') { if (-not $u.commit) { $bezGitu += "$($u.nazev) (git: $($v.Err))" }; continue }
    $head = $v.Out
    if ($u.commit) {
        if (-not $head.StartsWith($u.commit.ToLower())) { $jine += "$($u.nazev): manifest $($u.commit), instalace $($head.Substring(0, 7))" }
        continue
    }
    $doplnit[$u.nazev] = $head.Substring(0, 7)
    $st = Program "git" @("--no-optional-locks", "-C", $slozka, "status", "--porcelain", "--untracked-files=no")
    if ($st.Kod -eq 0 -and $st.Out) { $zmeny += $u.nazev }
}

Write-Host "Balíky bez commitu v manifestu, které mají v $CustomNodes git ($($doplnit.Count)):"
foreach ($n in ($doplnit.Keys | Sort-Object)) { Write-Host ("  {0,-45} {1}" -f $n, $doplnit[$n]) }
if ($zmeny.Count) { Write-Host "POZOR — místní změny v souborech (commit je základ, změny v něm nejsou): $($zmeny -join ', ')" }
if ($bezGitu.Count) { Write-Host "Bez gitu (nainstalováno Managerem ze zipu) — commit NEJDE zjistit, zůstávají nepřipnuté ($($bezGitu.Count)):"; $bezGitu | ForEach-Object { Write-Host "  $_" } }
if ($chybi.Count) { Write-Host "V instalaci chybí ($($chybi.Count)): $($chybi -join ', ')" }
if ($jine.Count) { Write-Host "Jiný commit než v manifestu (nepřepisuji):"; $jine | ForEach-Object { Write-Host "  $_" } }

if (-not $Zapsat) { Write-Host "Nic jsem nezapsal (přidej -Zapsat)."; exit 0 }
if (-not $doplnit.Count -and -not $verzeManager.Count) { Write-Host "Není co zapsat."; exit 0 }
$verzi = 0
foreach ($n in $verzeManager.Keys) {
    $vzor = '("nazev":\s*"' + [regex]::Escape($n) + '",(?:(?!\r?\n \})[\s\S])*?"commit":\s*null)(,?)(\r?\n)'
    $novy = [regex]::Replace($text, $vzor, { param($m) $m.Groups[1].Value + ',' + $m.Groups[3].Value + '  "verze_manager": "' + $verzeManager[$n] + '"' + $m.Groups[2].Value + $m.Groups[3].Value })
    if ($novy -ne $text) { $text = $novy; $verzi++ }
}
if ($verzi) { Write-Host "Zapsáno $verzi čísel verzí (verze_manager) u balíků bez gitu." }
$zapsano = 0
foreach ($n in $doplnit.Keys) {
    $vzor = '("nazev":\s*"' + [regex]::Escape($n) + '",(?:(?!\r?\n \})[\s\S])*?"commit":\s*)null'
    $novy = [regex]::Replace($text, $vzor, { param($m) $m.Groups[1].Value + '"' + $doplnit[$n] + '"' })
    if ($novy -ne $text) { $text = $novy; $zapsano++ } else { Write-Host "  nenašel jsem v manifestu `"commit`": null u $n — přeskočeno" }
}
foreach ($n in $doplnit.Keys) {
    $vzor = '("nazev":\s*"' + [regex]::Escape($n) + '",(?:(?!\r?\n \})[\s\S])*?"commit":\s*"[0-9a-f]+"),\r?\n\s*"pozn":\s*"nainstalov[^"]*"'
    $text = [regex]::Replace($text, $vzor, '$1')
}
$null = $text | ConvertFrom-Json
[IO.File]::WriteAllText($ManCesta, $text, (New-Object Text.UTF8Encoding($false)))
Write-Host "Zapsáno $zapsano commitů do $ManCesta."
