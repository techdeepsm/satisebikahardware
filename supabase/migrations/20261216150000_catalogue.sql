-- Phase (b): store settings, catalogue, home layout, feature flags.
-- Everyone (signed-in or anonymous) can read published rows. Writes come with the admin roles in phase (d).

create or replace function public.touch_updated_at()
returns trigger
language plpgsql
set search_path = ''
as $$
begin
  new.updated_at = now();
  return new;
end;
$$;

-- Store settings: exactly one row.
create table public.store_settings (
  id smallint primary key default 1 check (id = 1),
  name_bn text not null,
  name_en text not null default '',
  tagline_bn text not null default '',
  tagline_en text not null default '',
  address_bn text not null default '',
  address_en text not null default '',
  phone text not null,
  whatsapp text not null,
  latitude double precision,
  longitude double precision,
  -- {"MONDAY":[{"start":"08:00","end":"13:30"}, ...], ...}; a missing day is closed.
  weekly_hours jsonb not null default '{}'::jsonb,
  holidays date[] not null default '{}',
  closed_today_date date,
  logo_url text,
  default_language text not null default 'bn' check (default_language in ('bn', 'en')),
  time_zone text not null default 'Asia/Kolkata',
  updated_at timestamptz not null default now()
);

create table public.categories (
  id text primary key default gen_random_uuid()::text,
  name_bn text not null,
  name_en text not null default '',
  icon_url text,
  sort_order integer not null default 0,
  hidden boolean not null default false,
  updated_at timestamptz not null default now()
);

create table public.products (
  id text primary key default gen_random_uuid()::text,
  category_id text not null references public.categories (id) on update cascade on delete restrict,
  name_bn text not null,
  name_en text not null default '',
  description_bn text not null default '',
  description_en text not null default '',
  brand text,
  unit_bn text not null default '',
  unit_en text not null default '',
  price numeric(12, 2) check (price is null or price >= 0),
  show_price boolean not null default false,
  stock text not null default 'in_stock' check (stock in ('in_stock', 'low', 'out_of_stock')),
  featured boolean not null default false,
  sort_order integer not null default 0,
  image_urls text[] not null default '{}',
  -- Free-form attributes: {"size": {"bn": "...", "en": "..."}}
  attributes jsonb not null default '{}'::jsonb,
  status text not null default 'active' check (status in ('active', 'archived')),
  updated_at timestamptz not null default now()
);
create index products_category_idx on public.products (category_id);
create index products_updated_idx on public.products (updated_at);

create table public.product_variants (
  id text primary key default gen_random_uuid()::text,
  product_id text not null references public.products (id) on update cascade on delete cascade,
  label_bn text not null,
  label_en text not null default '',
  price numeric(12, 2) check (price is null or price >= 0),
  stock text not null default 'in_stock' check (stock in ('in_stock', 'low', 'out_of_stock')),
  sort_order integer not null default 0,
  updated_at timestamptz not null default now()
);
create index product_variants_product_idx on public.product_variants (product_id);

create table public.banners (
  id text primary key default gen_random_uuid()::text,
  image_url text not null,
  headline_bn text not null default '',
  headline_en text not null default '',
  link_type text not null default 'none' check (link_type in ('none', 'product', 'category')),
  link_id text,
  start_at timestamptz,
  end_at timestamptz,
  sort_order integer not null default 0,
  active boolean not null default true,
  updated_at timestamptz not null default now()
);

create table public.notices (
  id text primary key default gen_random_uuid()::text,
  text_bn text not null,
  text_en text not null default '',
  style text not null default 'info' check (style in ('info', 'warning', 'success', 'alert')),
  start_at timestamptz,
  end_at timestamptz,
  active boolean not null default true,
  updated_at timestamptz not null default now()
);

create table public.feature_flags (
  key text primary key,
  enabled boolean not null default false,
  min_app_version integer not null default 0,
  options jsonb not null default '{}'::jsonb,
  description text not null default '',
  updated_at timestamptz not null default now()
);

create table public.home_sections (
  id text primary key default gen_random_uuid()::text,
  type text not null,
  visible boolean not null default true,
  sort_order integer not null default 0,
  options jsonb not null default '{}'::jsonb,
  updated_at timestamptz not null default now()
);

do $$
declare t text;
begin
  foreach t in array array['store_settings','categories','products','product_variants','banners','notices','feature_flags','home_sections']
  loop
    execute format('create trigger %I_touch before update on public.%I for each row execute function public.touch_updated_at()', t, t);
    execute format('alter table public.%I enable row level security', t);
  end loop;
end $$;

-- Public read policies (anon covers customers before sign-in; authenticated covers anonymous-auth and staff).
create policy "store settings are public" on public.store_settings for select to anon, authenticated using (true);
create policy "visible categories are public" on public.categories for select to anon, authenticated using (not hidden);
create policy "active products are public" on public.products for select to anon, authenticated using (status = 'active');
create policy "variants of active products are public" on public.product_variants for select to anon, authenticated
  using (exists (select 1 from public.products p where p.id = product_id and p.status = 'active'));
create policy "active banners are public" on public.banners for select to anon, authenticated using (active);
create policy "active notices are public" on public.notices for select to anon, authenticated using (active);
create policy "feature flags are public" on public.feature_flags for select to anon, authenticated using (true);
create policy "home layout is public" on public.home_sections for select to anon, authenticated using (true);

-- Live updates in the app.
alter publication supabase_realtime add table
  public.store_settings, public.categories, public.products, public.product_variants,
  public.banners, public.notices, public.feature_flags, public.home_sections;
