@echo off
cd /d "%~dp0"
if exist build rmdir /s /q build
mkdir build\classes
javac -encoding UTF-8 --release 17 -cp "lib\*" -sourcepath src\main\java -d build\classes src\main\java\vn\qlda\App.java
if errorlevel 1 (
  echo Bien dich that bai. Can JDK 17 tro len.
  pause
  exit /b 1
)
xcopy /e /i /y /q src\main\resources build\classes >nul
jar --create --file QuanLyDuAn.jar --manifest manifest.txt -C build\classes .
echo Da tao QuanLyDuAn.jar
pause
