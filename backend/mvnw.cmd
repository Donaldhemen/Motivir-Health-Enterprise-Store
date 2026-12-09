@echo off
@REM Licensed to the Apache Software Foundation (ASF) under one
@REM or more contributor license agreements.

setlocal enabledelayedexpansion

set MAVEN_PROJECTBASEDIR=%~dp0
if "%MAVEN_PROJECTBASEDIR:~-1%"=="\" set MAVEN_PROJECTBASEDIR=%MAVEN_PROJECTBASEDIR:~0,-1%

set WRAPPER_PROPS=%MAVEN_PROJECTBASEDIR%\.mvn\wrapper\maven-wrapper.properties
for /f "tokens=1,* delims==" %%a in ('findstr /b "distributionUrl=" "%WRAPPER_PROPS%"') do set distributionUrl=%%b

if "%MAVEN_USER_HOME%"=="" set MAVEN_USER_HOME=%USERPROFILE%\.m2
set WRAPPER_DISTS=%MAVEN_USER_HOME%\wrapper\dists
for %%f in ("%distributionUrl%") do set DIST_FILE=%%~nxf
set DIST_NAME=%DIST_FILE:.zip=%
set DIST_DIR_NAME=%DIST_NAME:-bin=%
set MAVEN_HOME=%WRAPPER_DISTS%\%DIST_NAME%\%DIST_DIR_NAME%
set MVN_BIN=%MAVEN_HOME%\bin\mvn.cmd

if not exist "%MVN_BIN%" (
    if not exist "%WRAPPER_DISTS%\%DIST_NAME%" mkdir "%WRAPPER_DISTS%\%DIST_NAME%"
    powershell -NoProfile -Command "Invoke-WebRequest -Uri '%distributionUrl%' -OutFile '%WRAPPER_DISTS%\%DIST_NAME%\%DIST_FILE%'"
    powershell -NoProfile -Command "Expand-Archive -Path '%WRAPPER_DISTS%\%DIST_NAME%\%DIST_FILE%' -DestinationPath '%WRAPPER_DISTS%\%DIST_NAME%' -Force"
    del "%WRAPPER_DISTS%\%DIST_NAME%\%DIST_FILE%"
)

call "%MVN_BIN%" %*

