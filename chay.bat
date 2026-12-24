@echo off
cd /d "%~dp0"
where javaw >nul 2>nul
if errorlevel 1 (
  echo Chua cai Java. Hay cai JDK 17 tro len: https://adoptium.net
  pause
  exit /b 1
)
start "" javaw -jar QuanLyDuAn.jar
