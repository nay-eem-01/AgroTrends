-- V1 references the legacy users table. Hibernate fills in the other columns after Flyway.
DO $$
BEGIN
    IF to_regclass('public.users') IS NULL THEN
        CREATE TABLE public.users (id bigint PRIMARY KEY);
    END IF;
END $$;
