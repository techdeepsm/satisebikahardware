-- Phase (e), part 5: adding staff from the app.
-- A new staff member makes their own login in the app (email and password, then the email's
-- confirmation link). The owner adds their email under Staff with a role, before or after that:
--  * if a confirmed login with that email already exists, it becomes an admin at once;
--  * otherwise the email waits in staff_invites, and becomes an admin the moment a login with
--    that email is confirmed.
-- Nobody gets admin access from an unconfirmed email, so typing someone else's address in the
-- sign-up form gives nothing.

create table public.staff_invites (
  email text primary key check (email = lower(btrim(email)) and email ~ '^[^@\s]+@[^@\s]+\.[^@\s]+$'),
  display_name text not null default '' check (char_length(display_name) <= 80),
  role_id text not null references public.roles (id) on update cascade on delete cascade,
  invited_by uuid,
  created_at timestamptz not null default now()
);

alter table public.staff_invites enable row level security;
revoke all on public.staff_invites from anon, authenticated;
grant select, delete on public.staff_invites to authenticated;
create policy "staff managers read invites" on public.staff_invites for select to authenticated
  using (private.has_permission('staff.manage'));
create policy "staff managers cancel invites" on public.staff_invites for delete to authenticated
  using (private.has_permission('staff.manage'));

create trigger staff_invites_audit after insert or update or delete on public.staff_invites
  for each row execute function private.write_audit();

-- Adds a staff member by email. Returns 'added', 'invited' or 'already'.
create or replace function public.add_staff(p_email text, p_display_name text, p_role_id text)
returns text
language plpgsql
security definer
set search_path = ''
as $$
declare
  clean_email text := lower(btrim(coalesce(p_email, '')));
  clean_name text := left(btrim(coalesce(p_display_name, '')), 80);
  found_user uuid;
begin
  if not private.has_permission('staff.manage') then
    raise exception 'You can''t add staff' using errcode = '42501';
  end if;
  if clean_email !~ '^[^@\s]+@[^@\s]+\.[^@\s]+$' then
    raise exception 'That email doesn''t look right' using errcode = '22023';
  end if;
  if not exists (select 1 from public.roles where id = p_role_id) then
    raise exception 'That role no longer exists' using errcode = '22023';
  end if;
  if exists (select 1 from public.admins where lower(email) = clean_email) then
    return 'already';
  end if;

  select u.id into found_user
    from auth.users u
   where lower(u.email) = clean_email and u.email_confirmed_at is not null
   limit 1;

  if found_user is not null then
    insert into public.admins (user_id, email, display_name, role_id, active, created_by)
    values (found_user, clean_email, clean_name, p_role_id, true, (select auth.uid()))
    on conflict (user_id) do nothing;
    delete from public.staff_invites where email = clean_email;
    return 'added';
  end if;

  insert into public.staff_invites (email, display_name, role_id, invited_by)
  values (clean_email, clean_name, p_role_id, (select auth.uid()))
  on conflict (email) do update
    set display_name = excluded.display_name, role_id = excluded.role_id, invited_by = excluded.invited_by;
  return 'invited';
end;
$$;

revoke execute on function public.add_staff(text, text, text) from public, anon;
grant execute on function public.add_staff(text, text, text) to authenticated;

-- Turns a waiting invite into an admin row once a login with that email is confirmed.
create or replace function private.claim_staff_invite()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
  invite public.staff_invites%rowtype;
begin
  if new.email is null or new.email_confirmed_at is null then
    return null;
  end if;
  if tg_op = 'UPDATE' and old.email_confirmed_at is not null and lower(old.email) = lower(new.email) then
    return null;
  end if;
  select * into invite from public.staff_invites where email = lower(new.email);
  if not found then
    return null;
  end if;
  insert into public.admins (user_id, email, display_name, role_id, active, created_by)
  values (new.id, invite.email, invite.display_name, invite.role_id, true, invite.invited_by)
  on conflict (user_id) do nothing;
  delete from public.staff_invites where email = invite.email;
  return null;
end;
$$;

revoke execute on function private.claim_staff_invite() from public, anon, authenticated;

create trigger on_auth_user_confirmed_claim_invite
  after insert or update of email_confirmed_at, email on auth.users
  for each row execute function private.claim_staff_invite();
