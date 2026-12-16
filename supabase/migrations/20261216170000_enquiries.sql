-- Customer enquiries (phase c).
-- Customers can only send an enquiry; they can never read one back. The admin read and
-- update policies arrive with the admin roles in phase (d).

create table public.enquiries (
  -- Made on the phone, so an enquiry that is sent twice (flaky network) is stored once.
  id uuid primary key,
  name text not null check (char_length(btrim(name)) between 2 and 80),
  phone text not null check (phone ~ '^\+91[6-9][0-9]{9}$'),
  -- No foreign key: an enquiry about a product that was archived in the meantime still arrives.
  product_id text check (char_length(product_id) <= 100),
  product_name text check (char_length(product_name) <= 200),
  quantity text check (char_length(quantity) <= 40),
  message text check (char_length(message) <= 500),
  callback_time text not null default 'any' check (callback_time in ('any', 'morning', 'afternoon', 'evening')),
  language text not null default 'bn' check (language in ('bn', 'en')),
  status text not null default 'new' check (status in ('new', 'contacted', 'closed')),
  internal_note text check (char_length(internal_note) <= 2000),
  created_on_device timestamptz,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  schema_version int not null default 1,
  constraint enquiry_has_subject check (product_name is not null or coalesce(char_length(btrim(message)), 0) > 0)
);

create index enquiries_status_created_idx on public.enquiries (status, created_at desc);
create index enquiries_phone_created_idx on public.enquiries (phone, created_at desc);

create trigger enquiries_touch before update on public.enquiries
  for each row execute function public.touch_updated_at();

-- A new enquiry always starts as "new" with server time and no staff note, whatever the
-- sender put in those columns. Too many enquiries from one number in an hour, or from
-- everyone in a minute, are refused with HTTP 429 so the phone simply tries again later.
create or replace function public.enquiry_before_insert()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
  new.status := 'new';
  new.internal_note := null;
  new.created_at := now();
  new.updated_at := now();
  new.name := btrim(new.name);

  if (select count(*) from public.enquiries e
      where e.phone = new.phone and e.created_at > now() - interval '1 hour') >= 5 then
    raise sqlstate 'PT429' using message = 'Too many enquiries from this number. Please try again later.';
  end if;

  if (select count(*) from public.enquiries e
      where e.created_at > now() - interval '1 minute') >= 30 then
    raise sqlstate 'PT429' using message = 'Too many enquiries right now. Please try again later.';
  end if;

  return new;
end;
$$;

revoke all on function public.enquiry_before_insert() from public, anon, authenticated;

create trigger enquiries_before_insert before insert on public.enquiries
  for each row execute function public.enquiry_before_insert();

alter table public.enquiries enable row level security;

revoke all on public.enquiries from anon, authenticated;
grant insert on public.enquiries to anon, authenticated;

create policy "anyone can send an enquiry" on public.enquiries
  for insert to anon, authenticated
  with check (status = 'new' and internal_note is null);
