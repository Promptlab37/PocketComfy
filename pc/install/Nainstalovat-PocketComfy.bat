@echo off
rem PocketComfy pro PC / for PC - instalacni pruvodce (PowerShell, bez prav spravce / no admin rights).
rem Spusti bootstrap.ps1 z teze slozky nad timto repozitarem (pc\install -> koren repa). Parametry se predaji dal.
rem Nic nebere z PATH: PowerShell plnou cestou (i z 32bitoveho spoustece pres Sysnative).
setlocal
set "PCPS=%SystemRoot%\System32\WindowsPowerShell\v1.0\powershell.exe"
if exist "%SystemRoot%\Sysnative\WindowsPowerShell\v1.0\powershell.exe" set "PCPS=%SystemRoot%\Sysnative\WindowsPowerShell\v1.0\powershell.exe"
if not exist "%PCPS%" (
  echo Nenasel jsem Windows PowerShell / Windows PowerShell not found: "%PCPS%"
  pause
  exit /b 1
)
pushd "%~dp0..\.."
set "PCREPO=%CD%"
popd
"%PCPS%" -NoProfile -ExecutionPolicy Bypass -File "%~dp0bootstrap.ps1" -Zdroj "%PCREPO%" %*
set "PCKOD=%ERRORLEVEL%"
echo.
if not "%PCKOD%"=="0" echo Instalace skoncila chybou %PCKOD% / Install failed with code %PCKOD%.
pause
exit /b %PCKOD%
