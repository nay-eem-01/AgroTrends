# Bangla Grow Guides for review

This folder contains 100 additional draft guides for AgroTrends. The [winter tomato pilot](../tomato-winter-containers.json) brings the library to 101. The [manifest](manifest.json) gives each draft's slug, title, category and phase count.

| Type | Additional guides |
| --- | ---: |
| Crop, fruit, herb, flower and microgreen | 55 |
| Garden setup and care | 24 |
| Troubleshooting | 21 |

The library expands the 92 topic drafts, gives seven other starter guides full walkthroughs, and adds garden peas. Crop guides follow the work through harvest or flower cutting. Setup and troubleshooting guides end with a way to check the result. Each phase includes practical instructions, an observable check, a correction to try, a labeled illustration with Bangla alt text, and a question draft.

## Review in the staff editor

Each JSON file contains the `fields` and `steps` accepted by the staff draft API. Use the manifest slug with `POST /api/admin/grow-guides` for a new guide. For an existing starter, pass the current draft version to `PUT /api/admin/grow-guides/{id}/draft` and review its preview. The guide references an immutable step revision when published through the existing flow.

The 555 illustrations are served from `public/guide-media/library/` in the web repo. The images in the tomato pilot still use its original path. Include the matching web assets in any environment used for staff review or publication.

## Source scope

The source list on each guide identifies the relevant Bangladesh authorities or horticultural extension material. The drafts refer readers to local timing or labels where product, district or variety details vary. Historical sources and generic container references cannot confirm current nursery stock or validate a product rate for every pot or soil. A grower's or agronomist's editorial review is still part of publication.
