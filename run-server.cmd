@echo off
rem Launches the local Purpur test server (portable: uses the JDK provisioned
rem into .gradle-home by the Gradle toolchain, no system-wide install).
rem
rem --sun-misc-unsafe-memory-access=allow silences the JDK 24+ warning emitted
rem by Guice 7.0.0's relocated class definer (com.rally.libs.guice); the API
rem call is benign and Guice has no fixed release yet.
setlocal
set "ROOT=%~dp0"
set "JAVA=%ROOT%.gradle-home\jdks\eclipse_adoptium-25-amd64-windows.2\bin\java.exe"
if not exist "%JAVA%" (
  echo JDK 25 not provisioned yet - run: build.cmd :core:compileJava
  exit /b 1
)
if not exist "%ROOT%run\purpur.jar" (
  echo Server jar missing - run the purpur download step first
  exit /b 1
)
cd /d "%ROOT%run"
"%JAVA%" --sun-misc-unsafe-memory-access=allow -Xms512M -Xmx1024M -jar purpur.jar nogui
