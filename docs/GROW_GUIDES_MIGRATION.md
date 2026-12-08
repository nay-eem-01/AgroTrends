# Grow Guides startup

Hibernate creates the Grow Guides tables using the same startup configuration as the rest of AgroTrends. The tables are `public.grow_guide`, `public.grow_guide_revision`, `public.grow_guide_step`, `public.grow_plan`, and `public.grow_step_completion`.

[The bundled catalog](../src/main/resources/grow-guides/catalog.json) follows the admin create request format. On startup an empty catalog is loaded as published guides in one transaction. Once a guide exists, the loader skips the file. Admins can create, edit, publish, or delete guides from the dashboard. Publishing creates a revision for public readers. Saved checklists keep their original revisions. Deleting removes the guide from the dashboard and catalog and retains the revisions used by saved checklists.

The prototype tables and the former `grow_guides` namespace are independent of the new tables. An environment that ran the prototype starts with a new catalog and new checklists. Confirm that its old guide data is disposable before dropping the old namespace or prototype tables. Remove those objects only from the intended database after verifying which objects depend on them.
