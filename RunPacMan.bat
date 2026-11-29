@echo off
setlocal
cd /d "%~dp0"
call BuildPacMan.bat
if errorlevel 1 (
    pause
    exit /b 1
)
if "%~1"=="--benchmark" goto terminal
if "%~1"=="--console" goto terminal
start "" javaw -jar "%~dp0PacManArcade.jar"
exit /b 0
:terminal
java -jar PacManArcade.jar %*
if errorlevel 1 (
    echo The game could not run. Check that Java 17 or newer is installed.
    pause
    exit /b 1
)
pause
