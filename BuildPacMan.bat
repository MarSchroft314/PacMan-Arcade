@echo off
setlocal
cd /d "%~dp0"
if exist pacman-build\*.class del /q pacman-build\*.class
javac -g -encoding UTF-8 --release 17 -Xlint:all -d pacman-build PacManGame.java ArcadeMaps.java ArcadeModel.java ArcadeSound.java PacManArcade.java PacManGameTest.java ArcadeModelTest.java PacManArcadeUiTest.java
if errorlevel 1 (
    echo Build failed. Install JDK 17 or newer and make sure javac is on PATH.
    exit /b 1
)
rem Package classes only, so editor-copied resources never duplicate the embedded assets.
>pacman-build\jar-contents.args (
    echo --create --file PacManArcade.jar --main-class PacManGame
    for %%F in (pacman-build\*.class) do echo -C pacman-build %%~nxF
    echo -C . pacman-assets
)
jar @pacman-build\jar-contents.args
if errorlevel 1 (
    echo Could not create PacManArcade.jar. Make sure jar is on PATH.
    exit /b 1
)
echo Built PacManArcade.jar successfully.
