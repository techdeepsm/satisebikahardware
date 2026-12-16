-- The permission helpers are only for row level security, so they move out of the API schema.
-- admin_whoami stays public on purpose: the app calls it after sign-in, and it only ever
-- returns the caller's own admin record.
create schema if not exists private;
revoke all on schema private from public, anon;
grant usage on schema private to authenticated;

alter function public.my_permissions() set schema private;
alter function public.has_permission(text) set schema private;

create or replace function private.has_permission(permission text)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select permission = any (private.my_permissions());
$$;

-- Row level security already lets an admin read their own row and the roles, so the
-- sign-in check needs no extra rights.
alter function public.admin_whoami() security invoker;
