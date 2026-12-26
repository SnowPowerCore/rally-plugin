@echo off
rem Workspace-scoped Gradle launcher: keeps all Gradle state (wrapper dists,
rem caches, auto-provisioned JDKs) inside this repo instead of the user home.
setlocal
set "GRADLE_USER_HOME=%~dp0.gradle-home"
set "GRADLE_OPTS=-Dorg.gradle.daemon=false %GRADLE_OPTS%"
call "%~dp0gradlew.bat" %*
exit /b %ERRORLEVEL%
