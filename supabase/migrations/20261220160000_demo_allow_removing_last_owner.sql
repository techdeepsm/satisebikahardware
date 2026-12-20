-- The demo space may be left with no admins at all, so the demo login can be deleted in
-- Supabase and made again (for a new password). It must still never be left with admins
-- but no one who can manage staff.
create or replace function demo.keep_one_manager()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
  if exists (select 1 from demo.admins a where a.active)
     and not exists (
       select 1
         from demo.admins a
         join demo.roles r on r.id = a.role_id
        where a.active and 'staff.manage' = any (r.permissions)
     ) then
    raise exception 'At least one active admin must keep the staff.manage permission'
      using errcode = 'P0001';
  end if;
  return null;
end;
$$;
revoke all on function demo.keep_one_manager() from public, anon, authenticated;
