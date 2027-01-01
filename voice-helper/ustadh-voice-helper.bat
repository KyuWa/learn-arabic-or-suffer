@echo off
rem Starts the Arabic voice helper. Everything it installs stays in this folder; delete the folder to remove it.
setlocal
title Arabic voice helper
chcp 65001 >nul
cd /d "%~dp0"
echo Arabic voice helper. Keep this window open while you play; close it to turn voice answers off.
echo.
if exist "python-env\ready.txt" goto run
set "PY="
for %%v in (3.12 3.13 3.11 3.10) do if not defined PY py -%%v -c "" >nul 2>nul && set "PY=py -%%v"
if not defined PY python -c "import sys; sys.exit(not (3,10) <= sys.version_info < (3,14))" >nul 2>nul && set "PY=python"
if not defined PY goto nopython
echo First start: installing speech recognition (about 150 MB), then the Arabic model (about 490 MB). Please wait.
%PY% -m venv python-env || goto failed
"python-env\Scripts\python.exe" -m pip install --disable-pip-version-check -q -r requirements.txt || goto failed
echo ok> "python-env\ready.txt"
:run
"python-env\Scripts\python.exe" helper.py %*
if not errorlevel 1 exit /b 0
:failed
echo.
echo The voice helper stopped. Check your internet connection and start this file again.
pause
exit /b 1
:nopython
echo Python 3.10 to 3.13 is needed. Get it from https://www.python.org/downloads/ and start this file again.
pause
exit /b 1
