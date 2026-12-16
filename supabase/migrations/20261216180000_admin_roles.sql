-- Phase (d): admin accounts, editable roles and permission checks.
-- Admins sign in with Supabase Auth (email and password). Being signed in gives nothing by
-- itself: a person is an admin only while an active row in public.admins points at them, and
-- what they may do comes from their role's permission list. The app checks permissions, never
-- role names, and so do the policies below.

create table public.roles (
  id text primary key default gen_random_uuid()::text,
  name_bn text not null check (char_length(name_bn) between 1 and 60),
  name_en text not null default '' check (char_length(name_en) <= 60),
  permissions text[] not null default '{}',
  -- System roles (Owner) can be renamed but never deleted.
  is_system boolean not null default false,
  schema_version integer not null default 1,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  created_by uuid
);

create table public.admins (
  user_id uuid primary key references auth.users (id) on delete cascade,
  email text not null,
  display_name text not null default '' check (char_length(display_name) <= 80),
  role_id text not null references public.roles (id) on update cascade on delete restrict,
  active boolean not null default true,
  schema_version integer not null default 1,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  created_by uuid
);
create index admins_role_idx on public.admins (role_id);

create trigger roles_touch before update on public.roles
  for each row execute function public.touch_updated_at();
create trigger admins_touch before update on public.admins
  for each row execute function public.touch_updated_at();

-- The signed-in person's permissions; empty for anyone who isn't an active admin.
create or replace function public.my_permissions()
returns text[]
language sql
stable
security definer
set search_path = ''
as $$
  select coalesce(
    (select r.permissions
       from public.admins a
       join public.roles r on r.id = a.role_id
      where a.user_id = (select auth.uid()) and a.active),
    '{}'::text[]
  );
$$;

create or replace function public.has_permission(permission text)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select permission = any (public.my_permissions());
$$;

-- What the app reads right after sign-in. Null when the account is not an active admin.
create or replace function public.admin_whoami()
returns jsonb
language sql
stable
security definer
set search_path = ''
as $$
  select jsonb_build_object(
    'user_id', a.user_id,
    'email', a.email,
    'display_name', a.display_name,
    'role_id', r.id,
    'role_name_bn', r.name_bn,
    'role_name_en', r.name_en,
    'permissions', to_jsonb(r.permissions)
  )
    from public.admins a
    join public.roles r on r.id = a.role_id
   where a.user_id = (select auth.uid()) and a.active;
$$;

-- Never leave the shop without someone who can manage staff and roles: the last active
-- admin holding staff.manage can't be deactivated, removed or moved to a weaker role, and a
-- role change can't take staff.manage away from everyone.
create or replace function public.keep_one_manager()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
  if not exists (
    select 1
      from public.admins a
      join public.roles r on r.id = a.role_id
     where a.active and 'staff.manage' = any (r.permissions)
  ) then
    raise exception 'At least one active admin must keep the staff.manage permission'
      using errcode = 'P0001';
  end if;
  return null;
end;
$$;

create constraint trigger admins_keep_manager
  after update or delete on public.admins
  deferrable initially deferred
  for each row execute function public.keep_one_manager();
create constraint trigger roles_keep_manager
  after update on public.roles
  deferrable initially deferred
  for each row execute function public.keep_one_manager();

-- System roles can't be deleted.
create or replace function public.protect_system_roles()
returns trigger
language plpgsql
set search_path = ''
as $$
begin
  if old.is_system then
    raise exception 'The % role is built in and can''t be deleted', old.name_en using errcode = 'P0001';
  end if;
  return old;
end;
$$;
create trigger roles_protect before delete on public.roles
  for each row execute function public.protect_system_roles();

-- Row level security.
alter table public.roles enable row level security;
alter table public.admins enable row level security;

revoke all on public.roles from anon, authenticated;
revoke all on public.admins from anon, authenticated;
grant select, insert, update, delete on public.roles to authenticated;
grant select, insert, update, delete on public.admins to authenticated;

create policy "admins read roles" on public.roles
  for select to authenticated
  using (cardinality(public.my_permissions()) > 0);
create policy "role managers write roles" on public.roles
  for all to authenticated
  using (public.has_permission('roles.manage'))
  with check (public.has_permission('roles.manage'));

create policy "admins read themselves, managers read everyone" on public.admins
  for select to authenticated
  using (user_id = (select auth.uid()) or public.has_permission('staff.manage'));
create policy "staff managers write admins" on public.admins
  for all to authenticated
  using (public.has_permission('staff.manage'))
  with check (public.has_permission('staff.manage'));

-- Enquiries: customers could only send them until now; admins with the right permission
-- can now read them and change their status and internal note (nothing else).
grant select on public.enquiries to authenticated;
grant update (status, internal_note) on public.enquiries to authenticated;
create policy "admins read enquiries" on public.enquiries
  for select to authenticated
  using (public.has_permission('enquiries.view'));
create policy "admins handle enquiries" on public.enquiries
  for update to authenticated
  using (public.has_permission('enquiries.manage'))
  with check (public.has_permission('enquiries.manage'));

revoke execute on function public.my_permissions() from public, anon;
revoke execute on function public.has_permission(text) from public, anon;
revoke execute on function public.admin_whoami() from public, anon;
grant execute on function public.my_permissions() to authenticated;
grant execute on function public.has_permission(text) to authenticated;
grant execute on function public.admin_whoami() to authenticated;
revoke execute on function public.keep_one_manager() from public, anon, authenticated;
revoke execute on function public.protect_system_roles() from public, anon, authenticated;

-- The two default roles. Both are editable later; only Owner is built in.
insert into public.roles (id, name_bn, name_en, permissions, is_system) values
  ('owner', 'মালিক', 'Owner', array[
    'dashboard.view', 'products.edit', 'products.archive', 'stock.edit', 'categories.edit',
    'banners.edit', 'home.edit', 'notices.edit', 'push.send', 'enquiries.view',
    'enquiries.manage', 'enquiries.export', 'settings.edit', 'staff.manage', 'roles.manage',
    'features.manage', 'audit.view'
  ], true),
  ('staff', 'কর্মী', 'Staff', array[
    'dashboard.view', 'products.edit', 'stock.edit', 'enquiries.view', 'enquiries.manage'
  ], false);
