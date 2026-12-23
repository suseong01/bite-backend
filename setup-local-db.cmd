@echo off
rem Double-click to set up the local DB. Runs scripts/setup_local_db.sh with Git Bash (issue #160).
rem Keep this file ASCII only: cmd misreads Korean text depending on the code page.
setlocal
chcp 65001 >nul
cd /d "%~dp0"

rem Do not use "bash" from PATH: it can be WSL.
set "BASH_EXE=%ProgramFiles%\Git\bin\bash.exe"
if not exist "%BASH_EXE%" set "BASH_EXE=%LocalAppData%\Programs\Git\bin\bash.exe"
if not exist "%BASH_EXE%" for /f "delims=" %%G in ('where git 2^>nul') do if exist "%%~dpG..\bin\bash.exe" set "BASH_EXE=%%~dpG..\bin\bash.exe"
if not exist "%BASH_EXE%" goto no_bash

"%BASH_EXE%" scripts/setup_local_db.sh
set "RESULT=%ERRORLEVEL%"
goto end

:no_bash
echo Git Bash not found. Install Git for Windows: https://git-scm.com
set "RESULT=1"

:end
echo.
pause
exit /b %RESULT%
