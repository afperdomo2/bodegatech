-- ================================================================
-- V20261202001__add_supervisor_and_consultor_roles.sql
-- Amplía los roles disponibles: SUPERVISOR y CONSULTOR
-- ================================================================

ALTER TABLE user_roles DROP CONSTRAINT ck_user_roles_role;

ALTER TABLE user_roles
    ADD CONSTRAINT ck_user_roles_role
        CHECK (role IN ('ADMIN', 'SUPERVISOR', 'OPERADOR', 'CONSULTOR'));
