<#
Ověření instalace.
  powershell -ExecutionPolicy Bypass -File install\over.ps1 -Root D:\PocketComfy [-Port 8198] [-Cpu] [-Cely]

Bez -Cely: spustí ComfyUI z <Root> bez okna na zkušebním portu, počká na /object_info a porovná třídy uzlů
s manifest\classes.json (co appka posílá). Pak ComfyUI ukončí.
S -Cely navíc (fáze 2): spustí spouštěč launcher\pocketcomfy_server.py se zkušebním configem (<Root>\over-config.json:
porty -Port/-CorePort/-ServerPort, s -Cpu i `--cpu` pro ComfyUI, logy v <Root>\over_logs) a install\over_server.py
ověří GET /status, /core/status, /comfy/system_stats, / (HTML webu), SPA fallback a websocket /comfy/ws
(101 Switching Protocols). Nic negeneruje. Nakonec POST /vypnout a vše skončí (podprocesy ukončí spouštěč).
Ukončují se jen procesy, které tento skript sám spustil (podle PID).
#>
param([string]$Root = "D:\PocketComfy", [int]$Port = 8198, [int]$CorePort = 8195, [int]$ServerPort = 8197, [int]$CekatS = 600,
      [switch]$Cpu,
      [switch]$Cely,
      [switch]$BezTrid)
$ErrorActionPreference = "Stop"
$Repo = Split-Path -Parent $PSScriptRoot
$EnvPy = Join-Path $Root "env\Scripts\python.exe"; $ComfyDir = Join-Path $Root "ComfyUI"
$log = Join-Path $Root "over.log"
$rcTridy = 0; $rcCely = 0

if (-not $BezTrid) {
    $argv = @("main.py", "--listen", "127.0.0.1", "--port", "$Port", "--disable-auto-launch", "--dont-print-server",
              "--vram-headroom", "3", "--disable-pinned-memory", "--disable-fast-disk", "--preview-method", "latent2rgb")
    $sage = Start-Process -FilePath $EnvPy -ArgumentList @("-c", "`"import sageattention`"") -Wait -PassThru -NoNewWindow
    if ($sage.ExitCode -eq 0 -and -not $Cpu) { $argv += "--use-sage-attention" }
    if ($Cpu) { $argv += "--cpu" }
    if ($Cpu) { $env:CUDA_VISIBLE_DEVICES = "-1" }
    Write-Host "Spouštím ComfyUI: $EnvPy $($argv -join ' ')"
    $p = Start-Process -FilePath $EnvPy -ArgumentList $argv -WorkingDirectory $ComfyDir -PassThru -NoNewWindow -RedirectStandardOutput $log -RedirectStandardError (Join-Path $Root "over.err.log")
    try {
        $t0 = Get-Date; $zije = $false
        while (((Get-Date) - $t0).TotalSeconds -lt $CekatS) {
            if ($p.HasExited) { throw "ComfyUI skončilo (kód $($p.ExitCode)) – viz $log a over.err.log" }
            try { $null = Invoke-RestMethod "http://127.0.0.1:$Port/system_stats" -TimeoutSec 20; $zije = $true; break } catch { Start-Sleep 5 }
        }
        if (-not $zije) { throw "ComfyUI do $CekatS s neodpovědělo" }
        $rc = Start-Process -FilePath $EnvPy -ArgumentList @("`"$(Join-Path $PSScriptRoot 'porovnej_tridy.py')`"", "http://127.0.0.1:$Port", "`"$(Join-Path $Repo 'manifest\classes.json')`"", "`"$(Join-Path $Root 'over-chybi.txt')`"") -Wait -PassThru -NoNewWindow -WorkingDirectory $Root
        $rcTridy = $rc.ExitCode
    } finally {
        try {
            $deti = @(Get-CimInstance Win32_Process -Filter "ParentProcessId=$($p.Id)" -OperationTimeoutSec 15 -ErrorAction Stop)
            foreach ($d in $deti) { Stop-Process -Id $d.ProcessId -Force -ErrorAction SilentlyContinue; Write-Host "ComfyUI (PID $($d.ProcessId), potomek) ukončeno" }
        } catch { Write-Host "potomky PID $($p.Id) nejde zjistit ($_) — zkontroluj port $Port" }
        if (-not $p.HasExited) { Stop-Process -Id $p.Id -Force; Write-Host "ComfyUI (PID $($p.Id)) ukončeno" }
    }
}

if ($Cely) {
    $cfgCesta = Join-Path $Repo "launcher\config.json"
    if (-not (Test-Path $cfgCesta)) { throw "Chybí $cfgCesta — spusť install.ps1" }
    $cfg = Get-Content $cfgCesta -Raw | ConvertFrom-Json
    if (-not $cfg.core_jar -or -not (Test-Path $cfg.core_jar)) { throw "config.json nemá platný core_jar — spusť sestav_artefakty.ps1 a install.ps1 -JenJadro" }
    if (-not $cfg.java -or -not (Test-Path $cfg.java)) { throw "config.json nemá platnou cestu java (JRE) — spusť install.ps1 -JenJadro" }
    $test = [ordered]@{}
    foreach ($pr in $cfg.PSObject.Properties) { $test[$pr.Name] = $pr.Value }
    $test["porty"] = [ordered]@{ comfyui = $Port; core = $CorePort; server = $ServerPort }
    $test["kompatibilni_porty"] = $false
    $dalsi = @(); if ($cfg.comfyui_dalsi_parametry) { $dalsi = @($cfg.comfyui_dalsi_parametry | Where-Object { $_ -is [string] }) }
    if ($Cpu -and ($dalsi -notcontains "--cpu")) { $dalsi += "--cpu" }
    $test["comfyui_dalsi_parametry"] = $dalsi
    $test["logy"] = Join-Path $Root "over_logs"
    $testCfg = Join-Path $Root "over-config.json"
    [IO.File]::WriteAllText($testCfg, ($test | ConvertTo-Json -Depth 4), (New-Object Text.UTF8Encoding($false)))
    $skript = Join-Path $Repo "launcher\pocketcomfy_server.py"
    Write-Host "Spouštím server: $EnvPy $skript --config $testCfg (porty server $ServerPort, jádro $CorePort, ComfyUI $Port$(if ($Cpu) { ', --cpu' }))"
    $srv = Start-Process -FilePath $EnvPy -ArgumentList @("`"$skript`"", "--config", "`"$testCfg`"") -WorkingDirectory $Repo -PassThru -NoNewWindow `
        -RedirectStandardOutput (Join-Path $Root "over-server.out.log") -RedirectStandardError (Join-Path $Root "over-server.err.log")
    $null = $srv.Handle
    try {
        $rc = Start-Process -FilePath $EnvPy -ArgumentList @("`"$(Join-Path $PSScriptRoot 'over_server.py')`"", "http://127.0.0.1:$ServerPort", "--cekat", "$CekatS") -Wait -PassThru -NoNewWindow -WorkingDirectory $Root
        $rcCely = $rc.ExitCode
        if ($srv.HasExited) { Write-Host "POZOR: spouštěč skončil sám (kód $($srv.ExitCode)) — viz over-server.err.log"; $rcCely = 1 }
    } finally {
        try { $null = Invoke-RestMethod -Method Post "http://127.0.0.1:$ServerPort/vypnout" -TimeoutSec 5 } catch {}
        if (-not $srv.WaitForExit(40000)) { Stop-Process -Id $srv.Id -Force; Write-Host "spouštěč (PID $($srv.Id)) ukončen natvrdo" }
        else { Write-Host "spouštěč (PID $($srv.Id)) skončil, kód $($srv.ExitCode)" }
    }
}
if ($rcTridy) { Write-Host "Porovnání tříd: CHYBA ($rcTridy)" }
if ($Cely) { Write-Host "Celý server: $(if ($rcCely) { "CHYBA ($rcCely)" } else { 'OK' })" }
exit ([int]($rcTridy -ne 0) + [int]($rcCely -ne 0))
