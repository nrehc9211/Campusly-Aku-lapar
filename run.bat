@echo off
rem Compiles and starts Campusly, then opens http://localhost:8080. Needs only a JDK (17 or newer).
cd /d "%~dp0"
if not exist out mkdir out
javac -encoding UTF-8 --release 17 -d out -sourcepath src src\app\Main.java
if errorlevel 1 (
    echo Compile failed.
    pause
    exit /b 1
)
echo Starting Campusly... (close this window or press Ctrl+C to stop)
java -cp out app.Main
pause
