@echo off
cd /d "%~dp0"
if exist build\test rmdir /s /q build\test
mkdir build\test
javac -encoding UTF-8 --release 17 -cp "QuanLyDuAn.jar;lib\*;lib-test\*" -sourcepath src\test\java -d build\test src\test\java\vn\qlda\*.java src\test\java\vn\qlda\db\*.java src\test\java\vn\qlda\service\*.java src\test\java\vn\qlda\io\*.java src\test\java\vn\qlda\net\*.java src\test\java\vn\qlda\concurrent\*.java
if errorlevel 1 (
  pause
  exit /b 1
)
chcp 65001 >nul
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp "build\test;QuanLyDuAn.jar;lib\*;lib-test\*" org.junit.platform.console.ConsoleLauncher --scan-classpath build\test --disable-banner
pause
