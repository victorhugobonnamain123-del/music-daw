@echo off
setlocal
set GRADLE_VERSION=8.5
set GRADLE_DISTRIBUTION_URL=https\://services.gradle.org/distributions/gradle-%GRADLE_VERSION%-bin.zip

REM Determine the location of this script
set "SCRIPT_DIR=%~dp0"
set "GRADLE_USER_HOME=%SCRIPT_DIR%.gradle"

REM Check if gradle wrapper exists
if not exist "%SCRIPT_DIR%gradle\wrapper\gradle-wrapper.jar" (
    echo Downloading Gradle %GRADLE_VERSION%...
    powershell -Command "Invoke-WebRequest -Uri '%GRADLE_DISTRIBUTION_URL%' -OutFile '%SCRIPT_DIR%gradle-%GRADLE_VERSION%-bin.zip'"
    powershell -Command "Expand-Archive -Path '%SCRIPT_DIR%gradle-%GRADLE_VERSION%-bin.zip' -DestinationPath '%SCRIPT_DIR%' -Force"
    move "%SCRIPT_DIR%gradle-%GRADLE_VERSION%" "%SCRIPT_DIR%gradle" 2>nul
    del "%SCRIPT_DIR%gradle-%GRADLE_VERSION%-bin.zip"
)

REM Run gradle
"%SCRIPT_DIR%gradle\bin\gradle.bat" %*