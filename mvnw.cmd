@echo off
@rem Minimal Maven Wrapper launcher for Windows CMD / PowerShell (Apache Maven 3.9.16)
setlocal

set "MVN_VERSION=3.9.16"
set "MVN_URL=https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/%MVN_VERSION%/apache-maven-%MVN_VERSION%-bin.zip"
set "WRAPPER_DIR=%USERPROFILE%\.m2\wrapper\dists\apache-maven-%MVN_VERSION%"
set "MVN_HOME=%WRAPPER_DIR%\apache-maven-%MVN_VERSION%"
set "MVN_ZIP=%WRAPPER_DIR%\apache-maven-%MVN_VERSION%-bin.zip"

where mvn >nul 2>nul
if %ERRORLEVEL%==0 (
    mvn %*
    exit /b %ERRORLEVEL%
)

if not exist "%MVN_HOME%\bin\mvn.cmd" (
    echo Downloading Apache Maven %MVN_VERSION% to %WRAPPER_DIR% ...
    if not exist "%WRAPPER_DIR%" mkdir "%WRAPPER_DIR%"
    curl.exe -fsSL "%MVN_URL%" -o "%MVN_ZIP%"
    if errorlevel 1 (
        powershell -NoProfile -ExecutionPolicy Bypass -Command "[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12; Invoke-WebRequest -Uri '%MVN_URL%' -OutFile '%MVN_ZIP%' -UseBasicParsing"
    )
    if errorlevel 1 (
        echo Failed to download Apache Maven. Check internet connection.
        exit /b 1
    )
    tar.exe -xf "%MVN_ZIP%" -C "%WRAPPER_DIR%"
    if errorlevel 1 (
        powershell -NoProfile -ExecutionPolicy Bypass -Command "Expand-Archive -Path '%MVN_ZIP%' -DestinationPath '%WRAPPER_DIR%' -Force"
    )
    del /q "%MVN_ZIP%" >nul 2>nul
)

if not exist "%MVN_HOME%\bin\mvn.cmd" (
    echo Maven binary not found at "%MVN_HOME%\bin\mvn.cmd".
    exit /b 1
)

call "%MVN_HOME%\bin\mvn.cmd" %*
exit /b %ERRORLEVEL%
