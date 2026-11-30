@echo off
chcp 65001 >nul
setlocal
set "JAVA_HOME=C:\Program Files\Java\jdk-18.0.1.1"
set "GRADLE=D:\Data\gradle\gradle-8.5\bin\gradle.bat"
cd /d "%~dp0"
if not exist "%GRADLE%" (
  echo Gradle not found at %GRADLE%
  exit /b 1
)
call "%GRADLE%" %* assembleRelease --console=plain
pause
