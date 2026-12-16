-- Phase (e): admin editing of the shop's content, the activity log, photo storage and the
-- live "something changed" signal the customer app listens to.
-- Every change is checked here, on the server, against the signed-in admin's permissions.

-- 1. Every content row records when it was made, by whom, and its schema version.
do $$
declare t text;
begin
  foreach t in array array['store_settings','categories','products','product_variants','banners','notices','feature_flags','home_sections']
  loop
    execute format('alter table public.%I add column if not exists created_at timestamptz not null default now()', t);
    execute format('alter table public.%I add column if not exists created_by uuid default auth.uid()', t);
    execute format('alter table public.%I add column if not exists schema_version integer not null default 1', t);
  end loop;
end $$;

-- 2. Admins see everything, hidden and archived rows included. Customers still see only
--    what the phase (b) policies allow.
create policy "admins read all categories" on public.categories for select to authenticated
  using (private.has_permission('dashboard.view') or private.has_permission('categories.edit') or private.has_permission('products.edit'));
create policy "admins read all products" on public.products for select to authenticated
  using (private.has_permission('products.edit') or private.has_permission('stock.edit') or private.has_permission('dashboard.view'));
create policy "admins read all variants" on public.product_variants for select to authenticated
  using (private.has_permission('products.edit') or private.has_permission('stock.edit'));
create policy "admins read all banners" on public.banners for select to authenticated
  using (private.has_permission('banners.edit'));
create policy "admins read all notices" on public.notices for select to authenticated
  using (private.has_permission('notices.edit'));

-- 3. Who may change what. Customers (anon) never write content.
revoke insert, update, delete, truncate on
  public.store_settings, public.categories, public.products, public.product_variants,
  public.banners, public.notices, public.feature_flags, public.home_sections
  from anon;
revoke delete, truncate on public.store_settings, public.feature_flags from authenticated;
revoke delete, truncate on public.products from authenticated;
revoke truncate on public.categories, public.product_variants, public.banners, public.notices, public.home_sections from authenticated;

create policy "category editors write categories" on public.categories for all to authenticated
  using (private.has_permission('categories.edit')) with check (private.has_permission('categories.edit'));

-- Products are archived, never deleted, so old enquiries keep making sense.
create policy "product editors add products" on public.products for insert to authenticated
  with check (private.has_permission('products.edit'));
create policy "product and stock editors change products" on public.products for update to authenticated
  using (private.has_permission('products.edit') or private.has_permission('stock.edit') or private.has_permission('products.archive'))
  with check (private.has_permission('products.edit') or private.has_permission('stock.edit') or private.has_permission('products.archive'));

create policy "product editors write variants" on public.product_variants for all to authenticated
  using (private.has_permission('products.edit')) with check (private.has_permission('products.edit'));
create policy "stock editors change variant stock" on public.product_variants for update to authenticated
  using (private.has_permission('stock.edit')) with check (private.has_permission('stock.edit'));

create policy "banner editors write banners" on public.banners for all to authenticated
  using (private.has_permission('banners.edit')) with check (private.has_permission('banners.edit'));
create policy "notice editors write notices" on public.notices for all to authenticated
  using (private.has_permission('notices.edit')) with check (private.has_permission('notices.edit'));
create policy "home editors write home layout" on public.home_sections for all to authenticated
  using (private.has_permission('home.edit')) with check (private.has_permission('home.edit'));
create policy "settings editors change settings" on public.store_settings for update to authenticated
  using (private.has_permission('settings.edit')) with check (private.has_permission('settings.edit'));
create policy "feature managers change flags" on public.feature_flags for update to authenticated
  using (private.has_permission('features.manage')) with check (private.has_permission('features.manage'));

-- Row level security can't tell columns apart, so this trigger does: someone with only
-- stock.edit may change stock and nothing else, and archiving or restoring a product
-- needs products.archive.
create or replace function private.check_product_change()
returns trigger
language plpgsql
set search_path = ''
as $$
begin
  if coalesce((select auth.role()), '') <> 'authenticated' then
    return new;
  end if;
  if new.status is distinct from old.status and not private.has_permission('products.archive') then
    raise exception 'Archiving a product needs the products.archive permission' using errcode = '42501';
  end if;
  if not private.has_permission('products.edit') then
    if (to_jsonb(new) - array['stock','status','updated_at']) <> (to_jsonb(old) - array['stock','status','updated_at']) then
      raise exception 'You can change stock only' using errcode = '42501';
    end if;
    if new.stock is distinct from old.stock and not private.has_permission('stock.edit') then
      raise exception 'Changing stock needs the stock.edit permission' using errcode = '42501';
    end if;
  end if;
  return new;
end;
$$;
create trigger products_check_change before update on public.products
  for each row execute function private.check_product_change();

create or replace function private.check_variant_change()
returns trigger
language plpgsql
set search_path = ''
as $$
begin
  if (select auth.role()) = 'authenticated' and not private.has_permission('products.edit')
     and (to_jsonb(new) - array['stock','updated_at']) <> (to_jsonb(old) - array['stock','updated_at']) then
    raise exception 'You can change stock only' using errcode = '42501';
  end if;
  return new;
end;
$$;
create trigger product_variants_check_change before update on public.product_variants
  for each row execute function private.check_variant_change();

-- 4. Live updates: one tiny row whose version goes up after any content change. The
--    customer app listens to this row (Supabase Realtime) and downloads again, so an edit
--    shows on every phone within seconds, including rows that just became hidden.
create table public.content_version (
  id smallint primary key default 1 check (id = 1),
  version bigint not null default 0,
  changed_at timestamptz not null default now()
);
insert into public.content_version (id) values (1);
alter table public.content_version enable row level security;
revoke all on public.content_version from anon, authenticated;
grant select on public.content_version to anon, authenticated;
create policy "content version is public" on public.content_version for select to anon, authenticated using (true);

create or replace function private.bump_content_version()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
  update public.content_version set version = version + 1, changed_at = now() where id = 1;
  return null;
end;
$$;

do $$
declare t text;
begin
  foreach t in array array['store_settings','categories','products','product_variants','banners','notices','feature_flags','home_sections']
  loop
    execute format('create trigger %I_bump_version after insert or update or delete on public.%I for each statement execute function private.bump_content_version()', t, t);
  end loop;
end $$;

alter publication supabase_realtime add table public.content_version;

-- 5. Activity log: who changed what and when. Written only by these triggers.
create table public.audit_log (
  id bigint generated always as identity primary key,
  at timestamptz not null default now(),
  actor uuid,
  actor_email text,
  table_name text not null,
  row_id text,
  label text,
  action text not null check (action in ('insert', 'update', 'delete')),
  -- For an update, only the columns that changed: {"price": {"old": 380, "new": 395}}.
  changes jsonb not null default '{}'::jsonb
);
create index audit_log_at_idx on public.audit_log (at desc);
alter table public.audit_log enable row level security;
revoke all on public.audit_log from anon, authenticated;
grant select on public.audit_log to authenticated;
create policy "audit viewers read the log" on public.audit_log for select to authenticated
  using (private.has_permission('audit.view'));

create or replace function private.write_audit()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
  old_row jsonb := case when tg_op in ('UPDATE', 'DELETE') then to_jsonb(old) end;
  new_row jsonb := case when tg_op in ('INSERT', 'UPDATE') then to_jsonb(new) end;
  row_data jsonb := coalesce(new_row, old_row);
  diff jsonb := '{}'::jsonb;
  k text;
begin
  if tg_op = 'UPDATE' then
    for k in select jsonb_object_keys(new_row) loop
      if k not in ('updated_at') and (new_row -> k) is distinct from (old_row -> k) then
        diff := diff || jsonb_build_object(k, jsonb_build_object('old', old_row -> k, 'new', new_row -> k));
      end if;
    end loop;
    if diff = '{}'::jsonb then
      return null;
    end if;
  else
    diff := row_data - array['updated_at', 'created_at', 'created_by', 'schema_version'];
  end if;

  insert into public.audit_log (actor, actor_email, table_name, row_id, label, action, changes)
  values (
    (select auth.uid()),
    (select a.email from public.admins a where a.user_id = (select auth.uid())),
    tg_table_name,
    coalesce(row_data ->> 'id', row_data ->> 'key', row_data ->> 'user_id'),
    left(coalesce(row_data ->> 'name_bn', row_data ->> 'headline_bn', row_data ->> 'text_bn',
                  row_data ->> 'label_bn', row_data ->> 'name', row_data ->> 'email',
                  row_data ->> 'key', row_data ->> 'type'), 120),
    lower(tg_op),
    diff
  );
  return null;
end;
$$;

do $$
declare t text;
begin
  foreach t in array array['store_settings','categories','products','product_variants','banners','notices','feature_flags','home_sections','roles','admins']
  loop
    execute format('create trigger %I_audit after insert or update or delete on public.%I for each row execute function private.write_audit()', t, t);
  end loop;
end $$;
-- Customers sending an enquiry isn't an admin action; handling one is.
create trigger enquiries_audit after update or delete on public.enquiries
  for each row execute function private.write_audit();

revoke execute on function private.check_product_change() from public, anon, authenticated;
revoke execute on function private.check_variant_change() from public, anon, authenticated;
revoke execute on function private.bump_content_version() from public, anon, authenticated;
revoke execute on function private.write_audit() from public, anon, authenticated;

-- 6. Photos: one public bucket. Anyone can view; only admins who edit content can upload.
--    1 MB per file is plenty for photos the app has already shrunk to about 200 KB.
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values ('media', 'media', true, 1048576, array['image/jpeg', 'image/png', 'image/webp'])
on conflict (id) do nothing;

create policy "content editors upload media" on storage.objects for insert to authenticated
  with check (bucket_id = 'media' and (
    private.has_permission('products.edit') or private.has_permission('categories.edit')
    or private.has_permission('banners.edit') or private.has_permission('settings.edit')
    or private.has_permission('push.send')));
create policy "content editors replace media" on storage.objects for update to authenticated
  using (bucket_id = 'media' and (
    private.has_permission('products.edit') or private.has_permission('categories.edit')
    or private.has_permission('banners.edit') or private.has_permission('settings.edit')
    or private.has_permission('push.send')));
create policy "content editors remove media" on storage.objects for delete to authenticated
  using (bucket_id = 'media' and (
    private.has_permission('products.edit') or private.has_permission('categories.edit')
    or private.has_permission('banners.edit') or private.has_permission('settings.edit')
    or private.has_permission('push.send')));

-- 7. Dashboard numbers. Runs with the caller's rights, so each count only covers what the
--    caller may see. Views and search terms join this in phase (f) with analytics.
create or replace function public.admin_dashboard()
returns jsonb
language sql
stable
security invoker
set search_path = ''
as $$
  select jsonb_build_object(
    'enquiries_today', (select count(*) from public.enquiries
                         where created_at >= date_trunc('day', now() at time zone 'Asia/Kolkata') at time zone 'Asia/Kolkata'),
    'enquiries_week', (select count(*) from public.enquiries where created_at >= now() - interval '7 days'),
    'enquiries_new', (select count(*) from public.enquiries where status = 'new'),
    'enquiries_contacted', (select count(*) from public.enquiries where status = 'contacted'),
    'enquiries_closed_week', (select count(*) from public.enquiries where status = 'closed' and updated_at >= now() - interval '7 days'),
    'products_active', (select count(*) from public.products where status = 'active'),
    'products_low', (select count(*) from public.products where status = 'active' and stock = 'low'),
    'products_out', (select count(*) from public.products where status = 'active' and stock = 'out_of_stock'),
    'top_enquired', coalesce((
      select jsonb_agg(jsonb_build_object('name', t.product_name, 'count', t.n) order by t.n desc)
        from (select product_name, count(*) as n from public.enquiries
               where product_name is not null and created_at >= now() - interval '30 days'
               group by product_name order by n desc limit 5) t), '[]'::jsonb)
  );
$$;
revoke execute on function public.admin_dashboard() from public, anon;
grant execute on function public.admin_dashboard() to authenticated;
