# Supabase backend

Project: `satisebika-hardware` (Mumbai region, free plan).

- `migrations/`: SQL for tables, row-level security, triggers and the audit log, applied in file-name order.
  - `…_admin_content.sql`: who may change which content (by permission), the trigger that limits staff to stock changes, `content_version` for live updates, `audit_log`, the public `media` photo bucket (1 MB, JPEG/PNG/WebP) and the `admin_dashboard()` numbers.
- `functions/`: Edge Functions (`send-push`, `invite-staff`). Added with the Staff screen (phase e) and push (phase f).

Deploy with the **Supabase deploy** workflow (Actions tab, run manually). It needs the secrets listed in `docs/SETUP.md`.
