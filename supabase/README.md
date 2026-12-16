# Supabase backend

Project: `satisebika-hardware` (Mumbai region, free plan).

- `migrations/`: SQL for tables, row-level security, triggers and the audit log. Added in phase (b) onwards.
- `functions/`: Edge Functions (`send-push`, `invite-staff`). Added with the Staff screen (phase e) and push (phase f).

Deploy with the **Supabase deploy** workflow (Actions tab, run manually). It needs the secrets listed in `docs/SETUP.md`.
