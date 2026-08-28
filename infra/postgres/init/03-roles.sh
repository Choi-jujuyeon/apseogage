#!/bin/bash
# 서비스별 DB 계정과 권한.
#
# .sql 이 아니라 .sh 인 이유: 비밀번호를 환경변수에서 읽어야 한다.
# SQL 파일에 비밀번호를 적으면 Git 에 올라간다.
#
# Flyway 는 계정을 만들지 못하므로 이 스크립트가 먼저 실행되어야 한다.
set -e

: "${EDGE_DB_PASSWORD:?EDGE_DB_PASSWORD 가 필요합니다}"
: "${FINANCIAL_DB_PASSWORD:?FINANCIAL_DB_PASSWORD 가 필요합니다}"
: "${SCENARIO_DB_PASSWORD:?SCENARIO_DB_PASSWORD 가 필요합니다}"
: "${NOTIFICATION_DB_PASSWORD:?NOTIFICATION_DB_PASSWORD 가 필요합니다}"

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" <<SQL
-- ── 계정 ──────────────────────────────────────────────
CREATE ROLE edge_app         LOGIN PASSWORD '${EDGE_DB_PASSWORD}';
CREATE ROLE financial_app    LOGIN PASSWORD '${FINANCIAL_DB_PASSWORD}';
CREATE ROLE scenario_app     LOGIN PASSWORD '${SCENARIO_DB_PASSWORD}';
CREATE ROLE notification_app LOGIN PASSWORD '${NOTIFICATION_DB_PASSWORD}';

GRANT CONNECT ON DATABASE ${POSTGRES_DB} TO
    edge_app, financial_app, scenario_app, notification_app;

-- ── 자기 스키마만 소유 ────────────────────────────────
-- Flyway 가 테이블을 만들어야 하므로 CREATE 권한도 준다.
ALTER SCHEMA core         OWNER TO edge_app;
ALTER SCHEMA financial    OWNER TO financial_app;
ALTER SCHEMA simulation   OWNER TO scenario_app;
ALTER SCHEMA notification OWNER TO notification_app;
ALTER SCHEMA batch        OWNER TO financial_app;

GRANT USAGE, CREATE ON SCHEMA core         TO edge_app;
GRANT USAGE, CREATE ON SCHEMA financial    TO financial_app;
GRANT USAGE, CREATE ON SCHEMA simulation   TO scenario_app;
GRANT USAGE, CREATE ON SCHEMA notification TO notification_app;
GRANT USAGE, CREATE ON SCHEMA batch        TO financial_app;

-- ── 타 서비스 스키마 접근 차단 ────────────────────────
-- 스키마 소유자가 아니면 USAGE 가 없어 접근할 수 없다.
-- 명시적으로 한 번 더 회수해 의도를 드러낸다.
REVOKE ALL ON SCHEMA core         FROM financial_app, scenario_app, notification_app;
REVOKE ALL ON SCHEMA financial    FROM edge_app, scenario_app, notification_app;
REVOKE ALL ON SCHEMA simulation   FROM edge_app, financial_app, notification_app;
REVOKE ALL ON SCHEMA notification FROM edge_app, financial_app, scenario_app;
REVOKE ALL ON SCHEMA batch        FROM edge_app, scenario_app, notification_app;

-- ── search_path ───────────────────────────────────────
-- 각 계정이 자기 스키마를 기본으로 보게 한다.
ALTER ROLE edge_app         SET search_path TO core;
ALTER ROLE financial_app    SET search_path TO financial, batch;
ALTER ROLE scenario_app     SET search_path TO simulation;
ALTER ROLE notification_app SET search_path TO notification;

-- ── 타임존 ────────────────────────────────────────────
ALTER ROLE edge_app         SET timezone TO 'Asia/Seoul';
ALTER ROLE financial_app    SET timezone TO 'Asia/Seoul';
ALTER ROLE scenario_app     SET timezone TO 'Asia/Seoul';
ALTER ROLE notification_app SET timezone TO 'Asia/Seoul';
SQL

echo "roles ready"
