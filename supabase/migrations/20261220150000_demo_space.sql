-- Demo space for showing the admin app to other shop owners.
--
-- A demo login works in its own copy of every table: the schema `demo`, with helper
-- functions in `demo_private`. The shop app and the real admins only ever read `public`,
-- so nothing the demo login adds, sells or changes can reach the real shop, and the demo
-- login has no rights at all in `public` (it is never in public.admins).
--
-- The admin app asks for the `demo` schema (Accept-Profile / Content-Profile headers) when
-- the signed-in person is an admin in demo.admins rather than public.admins.
--
-- The copy is made from the live `public` definitions, so it matches them at the time this
-- runs. A later migration that changes a public table or function should be followed by
-- re-running the copy for that object (see docs/DEMO.md).

create schema if not exists demo;
create schema if not exists demo_private;

-- Turns SQL written for public/private into SQL for demo/demo_private.
create or replace function demo_private.map_sql(t text)
returns text
language sql
immutable
set search_path = ''
as $$
  select regexp_replace(regexp_replace(t, '\mprivate\.', 'demo_private.', 'g'), '\mpublic\.', 'demo.', 'g');
$$;

-- Created before the copy so the copied policies can call it; my_permissions arrives below.
set check_function_bodies = off;

-- True for anyone who is an active admin of the demo space.
create or replace function demo_private.is_member()
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select cardinality(demo_private.my_permissions()) > 0;
$$;

revoke all on function demo_private.is_member() from public, anon;
grant execute on function demo_private.is_member() to authenticated;

do $$
declare
  r record;
  v_roles text;
  v_cmd text;
  v_using text;
  v_check text;
begin
  -- Fully qualified names in every definition we read back.
  perform set_config('search_path', '', true);
  -- SQL functions may call ones created later in this loop.
  perform set_config('check_function_bodies', 'off', true);

  -- 1. Tables (columns, defaults, checks, keys, indexes, identity).
  for r in
    select c.relname, c.relrowsecurity
      from pg_class c join pg_namespace n on n.oid = c.relnamespace
     where n.nspname = 'public' and c.relkind = 'r'
     order by c.relname
  loop
    execute format('create table demo.%I (like public.%I including all)', r.relname, r.relname);
    if r.relrowsecurity then
      execute format('alter table demo.%I enable row level security', r.relname);
    end if;
  end loop;

  -- 2. Foreign keys, pointing at the demo copies (auth.users stays auth.users).
  for r in
    select c.relname, con.conname, pg_get_constraintdef(con.oid) as def
      from pg_constraint con
      join pg_class c on c.oid = con.conrelid
      join pg_namespace n on n.oid = c.relnamespace
     where n.nspname = 'public' and con.contype = 'f'
  loop
    execute format('alter table demo.%I add constraint %I %s', r.relname, r.conname, demo_private.map_sql(r.def));
  end loop;

  -- 3. Functions. claim_staff_invite is a trigger on auth.users and only serves the real shop.
  for r in
    select p.oid
      from pg_proc p join pg_namespace n on n.oid = p.pronamespace
     where n.nspname in ('public', 'private')
       and p.proname not in ('claim_staff_invite')
  loop
    execute demo_private.map_sql(pg_get_functiondef(r.oid));
  end loop;

  -- 4. Triggers.
  for r in
    select pg_get_triggerdef(t.oid) as def
      from pg_trigger t
      join pg_class c on c.oid = t.tgrelid
      join pg_namespace n on n.oid = c.relnamespace
     where n.nspname = 'public' and not t.tgisinternal
  loop
    execute demo_private.map_sql(r.def);
  end loop;

  -- 5. Row level security: the same rules, signed-in demo admins only (never anon).
  for r in
    select c.relname, pol.polname, pol.polcmd, pol.polpermissive,
           pg_get_expr(pol.polqual, pol.polrelid) as qual,
           pg_get_expr(pol.polwithcheck, pol.polrelid) as wcheck,
           array(select rolname from pg_roles where oid = any (pol.polroles) and rolname <> 'anon') as roles
      from pg_policy pol
      join pg_class c on c.oid = pol.polrelid
      join pg_namespace n on n.oid = c.relnamespace
     where n.nspname = 'public'
  loop
    v_roles := case when cardinality(r.roles) = 0 then 'authenticated' else array_to_string(r.roles, ', ') end;
    v_cmd := case r.polcmd when 'r' then 'select' when 'a' then 'insert' when 'w' then 'update' when 'd' then 'delete' else 'all' end;
    v_using := case when r.polcmd = 'a' then ''
                    else format(' using (demo_private.is_member() and (%s))', coalesce(demo_private.map_sql(r.qual), 'true')) end;
    v_check := case when r.polcmd in ('r', 'd') then ''
                    when r.wcheck is null and r.polcmd = 'a' then ' with check (demo_private.is_member())'
                    when r.wcheck is null then ''
                    else format(' with check (demo_private.is_member() and (%s))', demo_private.map_sql(r.wcheck)) end;
    execute format('create policy %I on demo.%I as %s for %s to %s%s%s',
                   r.polname, r.relname, case when r.polpermissive then 'permissive' else 'restrictive' end,
                   v_cmd, v_roles, v_using, v_check);
  end loop;

  -- 6. Table rights: what authenticated has on public, and nothing for anon.
  for r in
    select table_name, privilege_type
      from information_schema.role_table_grants
     where table_schema = 'public' and grantee = 'authenticated'
       and privilege_type in ('SELECT', 'INSERT', 'UPDATE', 'DELETE')
  loop
    execute format('grant %s on demo.%I to authenticated', r.privilege_type, r.table_name);
  end loop;
  for r in
    select cp.table_name, cp.privilege_type, string_agg(quote_ident(cp.column_name), ', ') as cols
      from information_schema.column_privileges cp
     where cp.table_schema = 'public' and cp.grantee = 'authenticated'
       and cp.privilege_type in ('INSERT', 'UPDATE')
       and not exists (select 1 from information_schema.role_table_grants g
                        where g.table_schema = 'public' and g.table_name = cp.table_name
                          and g.grantee = 'authenticated' and g.privilege_type = cp.privilege_type)
     group by cp.table_name, cp.privilege_type
  loop
    execute format('grant %s (%s) on demo.%I to authenticated', r.privilege_type, r.cols, r.table_name);
  end loop;

  -- 7. Function rights: the same functions authenticated may call on public.
  execute 'revoke all on all functions in schema demo, demo_private from public, anon, authenticated';
  execute 'grant execute on function demo_private.is_member() to authenticated';
  for r in
    select p.oid, n.nspname, p.proname, pg_get_function_identity_arguments(p.oid) as args
      from pg_proc p join pg_namespace n on n.oid = p.pronamespace
     where n.nspname in ('public', 'private')
       and p.proname not in ('claim_staff_invite', 'touch_updated_at')
       and has_function_privilege('authenticated', p.oid, 'EXECUTE')
  loop
    execute format('grant execute on function %s.%I(%s) to authenticated',
                   case r.nspname when 'public' then 'demo' else 'demo_private' end, r.proname,
                   demo_private.map_sql(r.args));
  end loop;
end $$;

revoke all on function demo_private.map_sql(text) from public, anon, authenticated;

grant usage on schema demo to authenticated, service_role;
grant usage on schema demo_private to authenticated;
grant all on all tables in schema demo to service_role;
grant usage on all sequences in schema demo to authenticated, service_role;

-- Photos the demo login uploads go to their own bucket.
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
select 'demo-media', 'demo-media', true, file_size_limit, allowed_mime_types
  from storage.buckets where id = 'media'
on conflict (id) do nothing;

create policy "demo editors upload demo media" on storage.objects for insert to authenticated
  with check (bucket_id = 'demo-media' and (demo_private.has_permission('products.edit') or demo_private.has_permission('categories.edit')
              or demo_private.has_permission('banners.edit') or demo_private.has_permission('settings.edit')));
create policy "demo editors replace demo media" on storage.objects for update to authenticated
  using (bucket_id = 'demo-media' and (demo_private.has_permission('products.edit') or demo_private.has_permission('categories.edit')
         or demo_private.has_permission('banners.edit') or demo_private.has_permission('settings.edit')));
create policy "demo editors remove demo media" on storage.objects for delete to authenticated
  using (bucket_id = 'demo-media' and (demo_private.has_permission('products.edit') or demo_private.has_permission('categories.edit')
         or demo_private.has_permission('banners.edit') or demo_private.has_permission('settings.edit')));

-- Let the database API serve the demo schema too (it is the same as adding `demo` under
-- Exposed schemas in the dashboard's API settings). anon has no rights in it.
alter role authenticator set pgrst.db_schemas = 'public, graphql_public, demo';
notify pgrst, 'reload config';
