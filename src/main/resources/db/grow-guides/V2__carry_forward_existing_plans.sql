DO $$
BEGIN
    IF to_regclass('public.grow_guide_revisions') IS NULL THEN
        RETURN;
    END IF;

    INSERT INTO grow_guides.guide (slug)
    SELECT DISTINCT slug FROM public.grow_guide_revisions ORDER BY slug;

    INSERT INTO grow_guides.revision (id, guide_id, version, fields, search_text, published_at)
    SELECT r.id, g.id, r.version,
           jsonb_strip_nulls(jsonb_build_object(
               'language', 'EN', 'kind', 'PLANT', 'group', r.category, 'title', r.title, 'summary', r.summary,
               'overview', r.content->>'overview', 'season', r.content->>'season',
               'materials', jsonb_build_array(r.content->>'container'),
               'care', jsonb_build_array(r.content->>'sunlight', r.content->>'watering'),
               'aliases', '[]'::jsonb, 'setups', '[]'::jsonb, 'links', '[]'::jsonb, 'sources', '[]'::jsonb)),
           lower(concat_ws(' ', r.title, r.slug, r.summary)), r.published_at
    FROM public.grow_guide_revisions r JOIN grow_guides.guide g USING (slug)
    WHERE r.published_at IS NOT NULL;

    UPDATE grow_guides.guide g SET published_revision_id = latest.id
    FROM (SELECT DISTINCT ON (guide_id) guide_id, id
          FROM grow_guides.revision ORDER BY guide_id, version DESC) latest
    WHERE g.id = latest.guide_id;

    INSERT INTO grow_guides.guide (id, slug, draft)
    SELECT DISTINCT ON (g.id) g.id, g.slug,
           jsonb_build_object(
               'fields', jsonb_strip_nulls(jsonb_build_object(
                   'language', 'EN', 'kind', 'PLANT', 'group', r.category, 'title', r.title,
                   'summary', r.summary, 'overview', r.content->>'overview', 'season', r.content->>'season',
                   'materials', jsonb_build_array(r.content->>'container'),
                   'care', jsonb_build_array(r.content->>'sunlight', r.content->>'watering'),
                   'aliases', '[]'::jsonb, 'setups', '[]'::jsonb, 'links', '[]'::jsonb, 'sources', '[]'::jsonb)),
               'steps', r.content->'steps')
    FROM public.grow_guide_revisions r JOIN grow_guides.guide g USING (slug)
    WHERE r.published_at IS NULL
    ORDER BY g.id, r.version DESC
    ON CONFLICT (id) DO UPDATE SET draft = EXCLUDED.draft;

    INSERT INTO grow_guides.step (revision_id, position, title, body)
    SELECT r.id, step.position, step.item->>'title', step.item->>'body'
    FROM public.grow_guide_revisions legacy JOIN grow_guides.revision r ON r.id = legacy.id
    CROSS JOIN LATERAL jsonb_array_elements(legacy.content->'steps') WITH ORDINALITY AS step(item, position);

    INSERT INTO grow_guides.plan (id, owner_id, revision_id, request_key, name, created_at)
    SELECT id, owner_id, revision_id, request_key, name, created_at FROM public.grow_plans;

    INSERT INTO grow_guides.progress (plan_id, revision_id, step_id, completed_at)
    SELECT p.id, p.revision_id, s.id, progress.completed_at
    FROM public.grow_plan_progress progress JOIN grow_guides.plan p ON p.id = progress.plan_id
    JOIN grow_guides.step s ON s.revision_id = p.revision_id AND s.position = progress.step_number;

    IF (SELECT count(*) FROM grow_guides.progress) <> (SELECT count(*) FROM public.grow_plan_progress) THEN
        RAISE EXCEPTION 'Grow guide progress could not be mapped to the migrated steps';
    END IF;

    PERFORM setval(pg_get_serial_sequence('grow_guides.revision', 'id'),
                   coalesce((SELECT max(id) FROM grow_guides.revision), 0) + 1, false);
    PERFORM setval(pg_get_serial_sequence('grow_guides.plan', 'id'),
                   coalesce((SELECT max(id) FROM grow_guides.plan), 0) + 1, false);
END $$;
