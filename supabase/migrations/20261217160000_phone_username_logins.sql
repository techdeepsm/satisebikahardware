-- Admin logins by mobile number or username instead of email.
-- Supabase Auth needs an email for a password login, so a mobile number or username is stored
-- as a made-up address on a domain that can never receive mail:
--   9876543210  ->  m9876543210@login.satisebika.invalid
--   ramesh      ->  u.ramesh@login.satisebika.invalid
-- The app does the same mapping when someone signs in. Real emails still work as before.
--
-- Nobody can prove a mobile number or username by email, so these logins are made by the
-- staff-signup Edge Function, and only for someone the owner already added under Staff. The owner
-- sees a 6-digit join code for each waiting person and gives it to them; the function checks the
-- code (5 wrong tries lock it) and makes a confirmed login, which the existing trigger turns into
-- an admin row at once.

-- The stored email for a sign-in name, or null when the name isn't a valid email, mobile or username.
create or replace function private.login_email(p_login text)
returns text
language plpgsql
immutable
set search_path = ''
as $$
declare
  s text := lower(btrim(coalesce(p_login, '')));
  d text;
begin
  if position('@' in s) > 0 then
    if s ~ '^[^@\s]+@[^@\s]+\.[^@\s]+$' then
      return s;
    end if;
    return null;
  end if;
  d := regexp_replace(s, '[\s().-]', '', 'g');
  if d ~ '^\+?[0-9]+$' then
    d := ltrim(d, '+');
    if length(d) = 12 and left(d, 2) = '91' then
      d := substr(d, 3);
    elsif length(d) = 11 and left(d, 1) = '0' then
      d := substr(d, 2);
    end if;
    if d ~ '^[6-9][0-9]{9}$' then
      return 'm' || d || '@login.satisebika.invalid';
    end if;
    return null;
  end if;
  if s ~ '^[a-z][a-z0-9._]{2,19}$' then
    return 'u.' || s || '@login.satisebika.invalid';
  end if;
  return null;
end;
$$;

revoke execute on function private.login_email(text) from public, anon, authenticated;

-- Join codes live in their own table, kept out of the activity log.
create table public.staff_join_codes (
  email text primary key references public.staff_invites (email) on update cascade on delete cascade,
  code text not null check (code ~ '^[0-9]{6}$'),
  tries integer not null default 0 check (tries >= 0),
  created_at timestamptz not null default now()
);

alter table public.staff_join_codes enable row level security;
revoke all on public.staff_join_codes from anon, authenticated;
grant select on public.staff_join_codes to authenticated;
create policy "staff managers read join codes" on public.staff_join_codes for select to authenticated
  using (private.has_permission('staff.manage'));

-- add_staff now takes an email, a mobile number or a username. Returns 'added', 'invited' or 'already'.
create or replace function public.add_staff(p_email text, p_display_name text, p_role_id text)
returns text
language plpgsql
security definer
set search_path = ''
as $$
declare
  clean_email text := private.login_email(p_email);
  clean_name text := left(btrim(coalesce(p_display_name, '')), 80);
  found_user uuid;
begin
  if not private.has_permission('staff.manage') then
    raise exception 'You can''t add staff' using errcode = '42501';
  end if;
  if clean_email is null then
    raise exception 'That mobile number or username doesn''t look right' using errcode = '22023';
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

  if clean_email like '%@login.satisebika.invalid' then
    insert into public.staff_join_codes (email, code)
    values (
      clean_email,
      lpad(((('x' || encode(extensions.gen_random_bytes(6), 'hex'))::bit(48)::bigint) % 1000000)::text, 6, '0')
    )
    on conflict (email) do update set code = excluded.code, tries = 0, created_at = now();
  end if;
  return 'invited';
end;
$$;

revoke execute on function public.add_staff(text, text, text) from public, anon;
grant execute on function public.add_staff(text, text, text) to authenticated;
