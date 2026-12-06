-- V1 references the legacy users table. On a fresh database Hibernate adds its other columns after Flyway.
CREATE TABLE IF NOT EXISTS public.users (id bigint PRIMARY KEY);
