-- ============================================================
-- StockCeram Pro — Script de configuration PostgreSQL
-- À exécuter UNE SEULE FOIS en tant que superuser (postgres)
-- ============================================================
-- Commande: psql -U postgres -f setup_postgres.sql

-- 1. Créer l'utilisateur
DO $$
BEGIN
   IF NOT EXISTS (SELECT FROM pg_catalog.pg_roles WHERE rolname = 'stockceram_user') THEN
      CREATE USER stockceram_user WITH PASSWORD 'stockceram_pass';
   ELSE
      ALTER USER stockceram_user WITH PASSWORD 'stockceram_pass';
   END IF;
END
$$;

-- 2. Créer la base de données (si elle n'existe pas)
SELECT 'CREATE DATABASE stockceram_db OWNER stockceram_user ENCODING ''UTF8'''
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'stockceram_db')\gexec

-- 3. Donner tous les droits
GRANT ALL PRIVILEGES ON DATABASE stockceram_db TO stockceram_user;

-- 4. Se connecter à la base et configurer le schéma public
\c stockceram_db
GRANT ALL ON SCHEMA public TO stockceram_user;
ALTER SCHEMA public OWNER TO stockceram_user;

\echo '✅ Utilisateur et base de données créés avec succès!'
\echo '   User:     stockceram_user'
\echo '   Password: stockceram_pass'
\echo '   Database: stockceram_db'
\echo ''
\echo 'Étape suivante: psql -U stockceram_user -d stockceram_db -f schema.sql'
