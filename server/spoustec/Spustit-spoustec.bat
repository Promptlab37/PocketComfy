@echo off
chcp 65001 >nul
cd /d "%~dp0"
if not exist config.json (
  echo Chybi config.json. Zkopiruj config.example.json na config.json a vypln cesty.
  pause
  exit /b 1
)
where python >nul 2>nul
if errorlevel 1 (
  echo Python neni v PATH. Nainstaluj Python 3.10 nebo novejsi.
  pause
  exit /b 1
)
echo PocketComfy spoustec bezi na 127.0.0.1:8191 (Ctrl+C ukonci).
python spoustec.py
