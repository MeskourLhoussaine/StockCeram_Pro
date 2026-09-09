@echo off
chcp 65001 >nul
echo ============================================
echo   StockCeram Pro - Configuration PostgreSQL
echo ============================================
echo.

:: Chercher psql dans les chemins courants
set PSQL=psql
where psql >nul 2>&1
if %ERRORLEVEL% NEQ 0 (
    if exist "C:\Program Files\PostgreSQL\16\bin\psql.exe" set PSQL="C:\Program Files\PostgreSQL\16\bin\psql.exe"
    if exist "C:\Program Files\PostgreSQL\15\bin\psql.exe" set PSQL="C:\Program Files\PostgreSQL\15\bin\psql.exe"
    if exist "C:\Program Files\PostgreSQL\14\bin\psql.exe" set PSQL="C:\Program Files\PostgreSQL\14\bin\psql.exe"
)

echo Etape 1: Creation de l'utilisateur et de la base de donnees...
echo (Le mot de passe superuser 'postgres' va etre demande)
echo.
%PSQL% -U postgres -f "src\main\resources\db\setup_postgres.sql"
if %ERRORLEVEL% NEQ 0 (
    echo [ERREUR] Echec de la configuration. Verifiez que PostgreSQL est installe et que le mot de passe postgres est correct.
    pause
    exit /b 1
)

echo.
echo Etape 2: Creation du schema (tables, sequences, index)...
%PSQL% -U stockceram_user -d stockceram_db -f "src\main\resources\db\schema.sql"
if %ERRORLEVEL% NEQ 0 (
    echo [ERREUR] Echec de la creation du schema.
    pause
    exit /b 1
)

echo.
echo Etape 3: Chargement des donnees de test (optionnel)...
set /p LOAD_DATA="Charger les donnees de test ? (o/n): "
if /i "%LOAD_DATA%"=="o" (
    %PSQL% -U stockceram_user -d stockceram_db -f "src\main\resources\db\data.sql"
)

echo.
echo ============================================
echo   Configuration terminee avec succes!
echo ============================================
echo   Base:     stockceram_db
echo   User:     stockceram_user
echo   Password: stockceram_pass
echo   Port:     5432
echo.
echo Vous pouvez maintenant lancer: mvn spring-boot:run
echo ============================================
pause
