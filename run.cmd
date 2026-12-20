@echo off
rem Double-click to start ReliefHub on Windows. Needs Java 21 and Maven on the PATH.
setlocal
cd /d "%~dp0"

where java >nul 2>nul
if errorlevel 1 goto nojava
for /f "tokens=3" %%v in ('java -version 2^>^&1 ^| findstr /i "version"') do set JVER=%%~v
for /f "tokens=1 delims=." %%m in ("%JVER%") do set JMAJOR=%%m
if %JMAJOR% LSS 21 goto oldjava

where mvn >nul 2>nul
if errorlevel 1 goto nomaven

echo Starting ReliefHub...
call mvn -q javafx:run
if errorlevel 1 pause
goto :eof

:nojava
echo Java was not found. Install Java 21, for example:
echo     winget install --id EclipseAdoptium.Temurin.21.JDK -e
pause
goto :eof

:oldjava
echo Java %JVER% is installed, but ReliefHub needs Java 21 or newer:
echo     winget install --id EclipseAdoptium.Temurin.21.JDK -e
pause
goto :eof

:nomaven
echo Maven was not found. Download it from https://maven.apache.org/download.cgi,
echo unzip it, and add its "bin" folder to your PATH.
pause
goto :eof
