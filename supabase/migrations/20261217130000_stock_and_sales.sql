-- Stock counts, stock in from suppliers, sales bills, reports, the daily cash close and shop
-- expenses. All of it is for admins only and is reached through the functions at the end,
-- never by reading these tables directly, so costs and profit stay hidden from customers and
-- from staff whose role can't see them. The shop app keeps reading products.stock, which now
-- follows the counted quantity for every product that has been counted (or bought in).

-- 1. New permissions. Owner gets all four; Staff may make bills and record stock coming in.
update public.roles
   set permissions = (select array_agg(distinct x order by x)
                        from unnest(permissions || array['sales.create', 'purchases.create', 'reports.view', 'cash.manage']) x)
 where id = 'owner';
update public.roles
   set permissions = (select array_agg(distinct x order by x)
                        from unnest(permissions || array['sales.create', 'purchases.create']) x)
 where id = 'staff';

-- 2. Helpers.
create or replace function private.shop_today()
returns date
language sql
stable
set search_path = ''
as $$
  select (now() at time zone 'Asia/Kolkata')::date;
$$;

create or replace function private.require_any(needed text[])
returns void
language plpgsql
stable
security definer
set search_path = ''
as $$
begin
  if not exists (select 1 from unnest(needed) n where private.has_permission(n)) then
    raise exception 'This needs the % permission', array_to_string(needed, ' or ') using errcode = '42501';
  end if;
end;
$$;

create or replace function private.stock_label(qty numeric, reorder_level numeric)
returns text
language sql
immutable
set search_path = ''
as $$
  select case when qty <= 0 then 'out_of_stock' when qty <= reorder_level then 'low' else 'in_stock' end;
$$;

-- 3. Tables.
-- One row per product once it has been counted or bought in. Products without a row (or with
-- tracked = false) keep the in/low/out label the admin sets by hand.
create table public.product_stock (
  product_id text primary key references public.products (id) on update cascade on delete cascade,
  tracked boolean not null default false,
  qty numeric(12, 3) not null default 0,
  avg_cost numeric(12, 2) not null default 0 check (avg_cost >= 0),
  reorder_level numeric(12, 3) not null default 0 check (reorder_level >= 0),
  barcode text unique check (barcode is null or char_length(barcode) between 3 and 40),
  updated_at timestamptz not null default now()
);

create table public.suppliers (
  id bigint generated always as identity primary key,
  name text not null check (char_length(btrim(name)) between 1 and 80),
  phone text check (phone is null or char_length(phone) <= 20),
  created_at timestamptz not null default now()
);
create unique index suppliers_name_idx on public.suppliers (lower(name));

create table public.purchases (
  id bigint generated always as identity primary key,
  client_id uuid unique,
  supplier_id bigint references public.suppliers (id) on delete set null,
  supplier_name text,
  invoice_no text check (invoice_no is null or char_length(invoice_no) <= 40),
  purchase_date date not null default private.shop_today(),
  total numeric(12, 2) not null default 0,
  paid numeric(12, 2) not null default 0 check (paid >= 0),
  paid_from text not null default 'cash' check (paid_from in ('cash', 'other')),
  note text check (note is null or char_length(note) <= 300),
  created_by uuid default auth.uid(),
  created_at timestamptz not null default now()
);

create table public.purchase_items (
  id bigint generated always as identity primary key,
  purchase_id bigint not null references public.purchases (id) on delete cascade,
  product_id text references public.products (id) on update cascade on delete set null,
  qty numeric(12, 3) not null check (qty > 0),
  unit_cost numeric(12, 2) not null check (unit_cost >= 0)
);
create index purchase_items_purchase_idx on public.purchase_items (purchase_id);

create table public.sales (
  id bigint generated always as identity primary key,
  client_id uuid unique,
  customer_name text check (customer_name is null or char_length(customer_name) <= 80),
  customer_phone text check (customer_phone is null or char_length(customer_phone) <= 20),
  subtotal numeric(12, 2) not null default 0,
  discount numeric(12, 2) not null default 0 check (discount >= 0),
  total numeric(12, 2) not null default 0,
  cost_total numeric(12, 2) not null default 0,
  cash_amount numeric(12, 2) not null default 0 check (cash_amount >= 0),
  upi_amount numeric(12, 2) not null default 0 check (upi_amount >= 0),
  due_amount numeric(12, 2) not null default 0 check (due_amount >= 0),
  status text not null default 'done' check (status in ('done', 'void')),
  note text check (note is null or char_length(note) <= 300),
  void_reason text check (void_reason is null or char_length(void_reason) <= 300),
  created_by uuid default auth.uid(),
  created_at timestamptz not null default now(),
  voided_by uuid,
  voided_at timestamptz
);
create index sales_created_idx on public.sales (created_at);

create table public.sale_items (
  id bigint generated always as identity primary key,
  sale_id bigint not null references public.sales (id) on delete cascade,
  product_id text references public.products (id) on update cascade on delete set null,
  name_bn text not null,
  name_en text not null default '',
  unit_bn text not null default '',
  unit_en text not null default '',
  qty numeric(12, 3) not null check (qty > 0),
  unit_price numeric(12, 2) not null check (unit_price >= 0),
  -- Null when the product wasn't counted yet, so its stock and cost aren't known.
  unit_cost numeric(12, 2)
);
create index sale_items_sale_idx on public.sale_items (sale_id);
create index sale_items_product_idx on public.sale_items (product_id);

create table public.stock_movements (
  id bigint generated always as identity primary key,
  product_id text not null references public.products (id) on update cascade on delete cascade,
  kind text not null check (kind in ('purchase', 'sale', 'count', 'adjust', 'damage', 'return', 'void')),
  qty_change numeric(12, 3) not null,
  balance_after numeric(12, 3) not null,
  unit_cost numeric(12, 2),
  unit_price numeric(12, 2),
  ref_type text check (ref_type in ('purchase', 'sale')),
  ref_id bigint,
  note text check (note is null or char_length(note) <= 300),
  created_by uuid default auth.uid(),
  created_at timestamptz not null default now()
);
create index stock_movements_product_idx on public.stock_movements (product_id, created_at desc);
create index stock_movements_sales_idx on public.stock_movements (product_id, created_at) where kind = 'sale';

create table public.expenses (
  id bigint generated always as identity primary key,
  client_id uuid unique,
  expense_date date not null default private.shop_today(),
  category text not null check (category in ('rent', 'electricity', 'wages', 'transport', 'tea_snacks', 'repairs', 'other')),
  amount numeric(12, 2) not null check (amount > 0),
  paid_from text not null default 'cash' check (paid_from in ('cash', 'other')),
  note text check (note is null or char_length(note) <= 300),
  created_by uuid default auth.uid(),
  created_at timestamptz not null default now()
);
create index expenses_date_idx on public.expenses (expense_date);

create table public.cash_closes (
  close_date date primary key,
  opening_cash numeric(12, 2) not null check (opening_cash >= 0),
  cash_sales numeric(12, 2) not null,
  cash_expenses numeric(12, 2) not null,
  cash_purchases numeric(12, 2) not null,
  expected numeric(12, 2) not null,
  counted numeric(12, 2) not null check (counted >= 0),
  difference numeric(12, 2) not null,
  note text check (note is null or char_length(note) <= 300),
  closed_by uuid default auth.uid(),
  closed_at timestamptz not null default now()
);

-- Nobody reads or writes these tables directly; the functions below check permissions.
do $$
declare t text;
begin
  foreach t in array array['product_stock','suppliers','purchases','purchase_items','sales','sale_items','stock_movements','expenses','cash_closes']
  loop
    execute format('alter table public.%I enable row level security', t);
    execute format('revoke all on public.%I from anon, authenticated', t);
  end loop;
end $$;

-- 4. The shop app's label follows the count. The sync runs as the database owner but the
--    signed-in admin's product rules still apply to their own edits, so it marks itself.
create or replace function private.check_product_change()
returns trigger
language plpgsql
set search_path = ''
as $$
begin
  if coalesce((select auth.role()), '') <> 'authenticated'
     or coalesce(current_setting('app.stock_sync', true), '') = 'on' then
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

-- A counted product's label can't be set by hand: it always follows the count.
create or replace function private.keep_counted_stock_label()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_label text;
begin
  select private.stock_label(s.qty, s.reorder_level) into v_label
    from public.product_stock s where s.product_id = new.id and s.tracked;
  if v_label is not null then
    new.stock := v_label;
  end if;
  return new;
end;
$$;
create trigger products_stock_label before update on public.products
  for each row execute function private.keep_counted_stock_label();

create or replace function private.apply_stock_label(p_product_id text)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_label text;
begin
  select private.stock_label(s.qty, s.reorder_level) into v_label
    from public.product_stock s where s.product_id = p_product_id and s.tracked;
  if v_label is null then
    return;
  end if;
  perform set_config('app.stock_sync', 'on', true);
  update public.products set stock = v_label where id = p_product_id and stock is distinct from v_label;
  perform set_config('app.stock_sync', 'off', true);
end;
$$;

-- The product's stock row, made if missing, locked until the end of the transaction.
create or replace function private.lock_stock(p_product_id text)
returns public.product_stock
language plpgsql
security definer
set search_path = ''
as $$
declare
  s public.product_stock;
begin
  if p_product_id is null or not exists (select 1 from public.products where id = p_product_id) then
    raise exception 'Unknown product %', coalesce(p_product_id, '(none)') using errcode = 'P0002';
  end if;
  insert into public.product_stock (product_id) values (p_product_id) on conflict (product_id) do nothing;
  select * into s from public.product_stock where product_id = p_product_id for update;
  return s;
end;
$$;

-- Changes a product's quantity, writes the history line and updates the shop label.
create or replace function private.move_stock(
  p_product_id text, p_kind text, p_change numeric, p_unit_cost numeric, p_unit_price numeric,
  p_ref_type text, p_ref_id bigint, p_note text)
returns numeric
language plpgsql
security definer
set search_path = ''
as $$
declare
  s public.product_stock;
  v_balance numeric;
begin
  s := private.lock_stock(p_product_id);
  v_balance := s.qty + p_change;
  update public.product_stock set qty = v_balance, tracked = true, updated_at = now() where product_id = p_product_id;
  insert into public.stock_movements (product_id, kind, qty_change, balance_after, unit_cost, unit_price, ref_type, ref_id, note)
  values (p_product_id, p_kind, p_change, v_balance, p_unit_cost, p_unit_price, p_ref_type, p_ref_id, nullif(btrim(p_note), ''));
  perform private.apply_stock_label(p_product_id);
  return v_balance;
end;
$$;

create or replace function private.admin_email(p_user uuid)
returns text
language sql
stable
security definer
set search_path = ''
as $$
  select coalesce(nullif(a.display_name, ''), a.email) from public.admins a where a.user_id = p_user;
$$;

-- 5. Stock.
-- Active products with their counts. One product when p_product_id is given (archived too).
-- Average cost only for roles that may see reports.
create or replace function public.inventory_list(p_product_id text default null)
returns jsonb
language plpgsql
stable
security definer
set search_path = ''
as $$
declare
  v_costs boolean;
begin
  perform private.require_any(array['stock.edit', 'sales.create', 'purchases.create', 'reports.view']);
  v_costs := private.has_permission('reports.view');
  return coalesce((
    select jsonb_agg(jsonb_build_object(
             'id', p.id, 'category_id', p.category_id, 'name_bn', p.name_bn, 'name_en', p.name_en,
             'brand', p.brand, 'unit_bn', p.unit_bn, 'unit_en', p.unit_en, 'price', p.price,
             'image', p.image_urls[1], 'stock', p.stock, 'status', p.status,
             'tracked', coalesce(s.tracked, false), 'qty', coalesce(s.qty, 0),
             'reorder_level', coalesce(s.reorder_level, 0), 'barcode', s.barcode,
             'avg_cost', case when v_costs and s.tracked then s.avg_cost end,
             'last_sale_at', (select max(m.created_at) from public.stock_movements m
                               where m.product_id = p.id and m.kind = 'sale'))
           order by p.sort_order, p.name_bn)
      from public.products p
      left join public.product_stock s on s.product_id = p.id
     where (p_product_id is null and p.status = 'active') or p.id = p_product_id), '[]'::jsonb);
end;
$$;

-- One product's history, newest first, with what came in and went out in the last 30 days.
create or replace function public.product_ledger(p_product_id text, p_limit integer default 200)
returns jsonb
language plpgsql
stable
security definer
set search_path = ''
as $$
declare
  v_costs boolean;
begin
  perform private.require_any(array['stock.edit', 'sales.create', 'purchases.create', 'reports.view']);
  v_costs := private.has_permission('reports.view');
  return jsonb_build_object(
    'item', public.inventory_list(p_product_id) -> 0,
    'sold_30d', coalesce((select -sum(qty_change) from public.stock_movements
                           where product_id = p_product_id and kind = 'sale' and created_at >= now() - interval '30 days'), 0),
    'bought_30d', coalesce((select sum(qty_change) from public.stock_movements
                             where product_id = p_product_id and kind = 'purchase' and created_at >= now() - interval '30 days'), 0),
    'movements', coalesce((
      select jsonb_agg(jsonb_build_object(
               'id', m.id, 'kind', m.kind, 'qty_change', m.qty_change, 'balance_after', m.balance_after,
               'unit_cost', case when v_costs then m.unit_cost end, 'unit_price', m.unit_price,
               'ref_type', m.ref_type, 'ref_id', m.ref_id, 'note', m.note,
               'by', private.admin_email(m.created_by), 'at', m.created_at)
             order by m.created_at desc, m.id desc)
        from (select * from public.stock_movements where product_id = p_product_id
               order by created_at desc, id desc limit greatest(1, least(coalesce(p_limit, 200), 1000))) m), '[]'::jsonb));
end;
$$;

-- count: p_qty is what is on the shelf now. adjust: p_qty is a signed change.
-- damage: p_qty went bad or missing. return: p_qty came back from a customer.
create or replace function public.adjust_stock(p_product_id text, p_kind text, p_qty numeric, p_note text default null)
returns numeric
language plpgsql
security definer
set search_path = ''
as $$
declare
  s public.product_stock;
  v_change numeric;
begin
  perform private.require_any(array['stock.edit']);
  if p_qty is null or p_kind is null then
    raise exception 'Enter a quantity' using errcode = '22023';
  end if;
  s := private.lock_stock(p_product_id);
  v_change := case p_kind
    when 'count' then p_qty - s.qty
    when 'adjust' then p_qty
    when 'damage' then -abs(p_qty)
    when 'return' then abs(p_qty)
  end;
  if v_change is null then
    raise exception 'Unknown kind %', p_kind using errcode = '22023';
  end if;
  if p_kind = 'count' and p_qty < 0 then
    raise exception 'A count can''t be below zero' using errcode = '22023';
  end if;
  if p_kind <> 'count' and v_change = 0 then
    raise exception 'Enter a quantity' using errcode = '22023';
  end if;
  return private.move_stock(p_product_id, p_kind, v_change, null, null, null, null, p_note);
end;
$$;

-- Reorder level and barcode; the average cost (for stock that was already in the shop) only
-- for roles that may see reports. A blank barcode removes it.
create or replace function public.set_stock_settings(
  p_product_id text, p_reorder_level numeric, p_barcode text default null, p_avg_cost numeric default null)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  s public.product_stock;
begin
  perform private.require_any(array['stock.edit']);
  if p_reorder_level is null or p_reorder_level < 0 then
    raise exception 'The low stock level can''t be below zero' using errcode = '22023';
  end if;
  if p_avg_cost is not null and not private.has_permission('reports.view') then
    raise exception 'Setting the cost needs the reports.view permission' using errcode = '42501';
  end if;
  if p_avg_cost is not null and p_avg_cost < 0 then
    raise exception 'The cost can''t be below zero' using errcode = '22023';
  end if;
  s := private.lock_stock(p_product_id);
  update public.product_stock
     set reorder_level = p_reorder_level,
         barcode = nullif(btrim(p_barcode), ''),
         avg_cost = coalesce(p_avg_cost, avg_cost),
         updated_at = now()
   where product_id = p_product_id;
  perform private.apply_stock_label(p_product_id);
end;
$$;

-- Gives every active product without a barcode its own code (SB00001, SB00002...).
create or replace function public.assign_barcodes()
returns integer
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_next integer;
  v_count integer := 0;
  r record;
begin
  perform private.require_any(array['stock.edit']);
  select coalesce(max(substring(barcode from 3)::integer), 0) + 1 into v_next
    from public.product_stock where barcode ~ '^SB[0-9]{5,}$';
  for r in select p.id from public.products p left join public.product_stock s on s.product_id = p.id
            where p.status = 'active' and s.barcode is null order by p.sort_order, p.name_bn loop
    perform private.lock_stock(r.id);
    update public.product_stock set barcode = 'SB' || lpad(v_next::text, 5, '0'), updated_at = now() where product_id = r.id;
    v_next := v_next + 1;
    v_count := v_count + 1;
  end loop;
  return v_count;
end;
$$;

-- 6. Stock in. p: {client_id, supplier_name, supplier_phone, invoice_no, purchase_date, paid,
--    paid_from, note, items: [{product_id, qty, unit_cost}]}. Average cost is updated per item.
create or replace function public.record_purchase(p jsonb)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_id bigint;
  v_client uuid := nullif(p ->> 'client_id', '')::uuid;
  v_name text := nullif(btrim(p ->> 'supplier_name'), '');
  v_phone text := nullif(btrim(p ->> 'supplier_phone'), '');
  v_supplier bigint;
  v_paid numeric := coalesce(nullif(p ->> 'paid', '')::numeric, 0);
  v_total numeric := 0;
  v_item jsonb;
  v_qty numeric;
  v_cost numeric;
  s public.product_stock;
  v_base numeric;
begin
  perform private.require_any(array['purchases.create']);
  if v_client is not null then
    select id into v_id from public.purchases where client_id = v_client;
    if v_id is not null then
      return jsonb_build_object('id', v_id, 'total', (select total from public.purchases where id = v_id));
    end if;
  end if;
  if jsonb_typeof(p -> 'items') is distinct from 'array' or jsonb_array_length(p -> 'items') = 0 then
    raise exception 'Add at least one item' using errcode = '22023';
  end if;
  if v_name is not null then
    select id into v_supplier from public.suppliers where lower(name) = lower(v_name);
    if v_supplier is null then
      insert into public.suppliers (name, phone) values (v_name, v_phone) returning id into v_supplier;
    elsif v_phone is not null then
      update public.suppliers set phone = v_phone where id = v_supplier;
    end if;
  end if;
  insert into public.purchases (client_id, supplier_id, supplier_name, invoice_no, purchase_date, paid_from, note)
  values (v_client, v_supplier, v_name, nullif(btrim(p ->> 'invoice_no'), ''),
          coalesce(nullif(p ->> 'purchase_date', '')::date, private.shop_today()),
          coalesce(nullif(p ->> 'paid_from', ''), 'cash'), nullif(btrim(p ->> 'note'), ''))
  returning id into v_id;
  for v_item in select value from jsonb_array_elements(p -> 'items') loop
    v_qty := nullif(v_item ->> 'qty', '')::numeric;
    v_cost := coalesce(nullif(v_item ->> 'unit_cost', '')::numeric, 0);
    if v_qty is null or v_qty <= 0 then
      raise exception 'Each item needs a quantity above zero' using errcode = '22023';
    end if;
    if v_cost < 0 then
      raise exception 'A cost can''t be below zero' using errcode = '22023';
    end if;
    s := private.lock_stock(v_item ->> 'product_id');
    v_base := greatest(s.qty, 0);
    update public.product_stock
       set avg_cost = case when v_base + v_qty > 0 then round((v_base * s.avg_cost + v_qty * v_cost) / (v_base + v_qty), 2) else v_cost end
     where product_id = s.product_id;
    perform private.move_stock(s.product_id, 'purchase', v_qty, v_cost, null, 'purchase', v_id, null);
    insert into public.purchase_items (purchase_id, product_id, qty, unit_cost) values (v_id, s.product_id, v_qty, v_cost);
    v_total := v_total + round(v_qty * v_cost, 2);
  end loop;
  if v_paid < 0 or v_paid > v_total + 0.005 then
    raise exception 'The amount paid must be between 0 and the bill total' using errcode = '22023';
  end if;
  update public.purchases set total = v_total, paid = v_paid where id = v_id;
  return jsonb_build_object('id', v_id, 'total', v_total);
end;
$$;

create or replace function public.supplier_list()
returns jsonb
language plpgsql
stable
security definer
set search_path = ''
as $$
begin
  perform private.require_any(array['purchases.create', 'reports.view']);
  return coalesce((select jsonb_agg(jsonb_build_object('id', s.id, 'name', s.name, 'phone', s.phone) order by s.name)
                     from public.suppliers s), '[]'::jsonb);
end;
$$;

-- Recent stock-in bills, newest first.
create or replace function public.recent_purchases(p_from date, p_to date)
returns jsonb
language plpgsql
stable
security definer
set search_path = ''
as $$
begin
  perform private.require_any(array['purchases.create', 'reports.view']);
  return coalesce((
    select jsonb_agg(jsonb_build_object(
             'id', x.id, 'supplier_name', x.supplier_name, 'invoice_no', x.invoice_no,
             'purchase_date', x.purchase_date, 'total', x.total, 'paid', x.paid, 'paid_from', x.paid_from,
             'items', (select count(*) from public.purchase_items i where i.purchase_id = x.id),
             'by', private.admin_email(x.created_by), 'at', x.created_at)
           order by x.purchase_date desc, x.id desc)
      from (select * from public.purchases where purchase_date between p_from and p_to
             order by purchase_date desc, id desc limit 500) x), '[]'::jsonb);
end;
$$;

-- 7. Sales. p: {client_id, customer_name, customer_phone, discount, cash, upi, due, note,
--    items: [{product_id, qty, unit_price}]}. Counted products can't be sold beyond their stock.
create or replace function public.record_sale(p jsonb)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_id bigint;
  v_client uuid := nullif(p ->> 'client_id', '')::uuid;
  v_discount numeric := coalesce(nullif(p ->> 'discount', '')::numeric, 0);
  v_cash numeric := coalesce(nullif(p ->> 'cash', '')::numeric, 0);
  v_upi numeric := coalesce(nullif(p ->> 'upi', '')::numeric, 0);
  v_due numeric := coalesce(nullif(p ->> 'due', '')::numeric, 0);
  v_subtotal numeric := 0;
  v_cost numeric := 0;
  v_total numeric;
  v_item jsonb;
  v_qty numeric;
  v_price numeric;
  v_unit_cost numeric;
  pr public.products;
  s public.product_stock;
  v_existing public.sales;
begin
  perform private.require_any(array['sales.create']);
  if v_client is not null then
    select * into v_existing from public.sales where client_id = v_client;
    if v_existing.id is not null then
      return jsonb_build_object('id', v_existing.id, 'total', v_existing.total,
        'profit', case when private.has_permission('reports.view') then v_existing.total - v_existing.cost_total end);
    end if;
  end if;
  if jsonb_typeof(p -> 'items') is distinct from 'array' or jsonb_array_length(p -> 'items') = 0 then
    raise exception 'Add at least one item' using errcode = '22023';
  end if;
  insert into public.sales (client_id, customer_name, customer_phone, note)
  values (v_client, nullif(btrim(p ->> 'customer_name'), ''), nullif(btrim(p ->> 'customer_phone'), ''), nullif(btrim(p ->> 'note'), ''))
  returning id into v_id;
  for v_item in select value from jsonb_array_elements(p -> 'items') loop
    select * into pr from public.products where id = v_item ->> 'product_id';
    if pr.id is null then
      raise exception 'Unknown product %', coalesce(v_item ->> 'product_id', '(none)') using errcode = 'P0002';
    end if;
    v_qty := nullif(v_item ->> 'qty', '')::numeric;
    v_price := coalesce(nullif(v_item ->> 'unit_price', '')::numeric, pr.price);
    if v_qty is null or v_qty <= 0 then
      raise exception 'Each item needs a quantity above zero' using errcode = '22023';
    end if;
    if v_price is null or v_price < 0 then
      raise exception 'Enter a price for %', coalesce(nullif(pr.name_en, ''), pr.name_bn) using errcode = '22023';
    end if;
    s := private.lock_stock(pr.id);
    if s.tracked then
      if s.qty < v_qty then
        raise exception 'Only % % of % left', trim_scale(s.qty), coalesce(nullif(pr.unit_en, ''), pr.unit_bn),
          coalesce(nullif(pr.name_en, ''), pr.name_bn) using errcode = 'P0001';
      end if;
      v_unit_cost := s.avg_cost;
      perform private.move_stock(pr.id, 'sale', -v_qty, s.avg_cost, v_price, 'sale', v_id, null);
    else
      v_unit_cost := null;
    end if;
    insert into public.sale_items (sale_id, product_id, name_bn, name_en, unit_bn, unit_en, qty, unit_price, unit_cost)
    values (v_id, pr.id, pr.name_bn, pr.name_en, pr.unit_bn, pr.unit_en, v_qty, v_price, v_unit_cost);
    v_subtotal := v_subtotal + round(v_qty * v_price, 2);
    v_cost := v_cost + round(v_qty * coalesce(v_unit_cost, 0), 2);
  end loop;
  v_total := v_subtotal - v_discount;
  if v_discount < 0 or v_total < 0 then
    raise exception 'The discount can''t be more than the bill' using errcode = '22023';
  end if;
  if v_cash < 0 or v_upi < 0 or v_due < 0 or abs(v_cash + v_upi + v_due - v_total) > 0.009 then
    raise exception 'Cash, UPI and due must add up to the total' using errcode = '22023';
  end if;
  update public.sales
     set subtotal = v_subtotal, discount = v_discount, total = v_total, cost_total = v_cost,
         cash_amount = v_cash, upi_amount = v_upi, due_amount = v_due
   where id = v_id;
  return jsonb_build_object('id', v_id, 'total', v_total,
    'profit', case when private.has_permission('reports.view') then v_total - v_cost end);
end;
$$;

-- Cancels a bill and puts its counted items back on the shelf.
create or replace function public.void_sale(p_id bigint, p_reason text default null)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_sale public.sales;
  i record;
begin
  perform private.require_any(array['reports.view']);
  select * into v_sale from public.sales where id = p_id for update;
  if v_sale.id is null then
    raise exception 'No bill %', p_id using errcode = 'P0002';
  end if;
  if v_sale.status = 'void' then
    return;
  end if;
  for i in select * from public.sale_items where sale_id = p_id and unit_cost is not null and product_id is not null loop
    perform private.move_stock(i.product_id, 'void', i.qty, i.unit_cost, i.unit_price, 'sale', p_id, p_reason);
  end loop;
  update public.sales set status = 'void', void_reason = nullif(btrim(p_reason), ''), voided_by = auth.uid(), voided_at = now()
   where id = p_id;
end;
$$;

create or replace function private.sale_json(x public.sales, with_items boolean)
returns jsonb
language sql
stable
security definer
set search_path = ''
as $$
  select jsonb_build_object(
    'id', x.id, 'customer_name', x.customer_name, 'customer_phone', x.customer_phone,
    'subtotal', x.subtotal, 'discount', x.discount, 'total', x.total,
    'cash', x.cash_amount, 'upi', x.upi_amount, 'due', x.due_amount, 'status', x.status,
    'note', x.note, 'void_reason', x.void_reason,
    'profit', case when private.has_permission('reports.view') then x.total - x.cost_total end,
    'by', private.admin_email(x.created_by), 'at', x.created_at,
    'item_count', (select count(*) from public.sale_items i where i.sale_id = x.id),
    'first_item', (select jsonb_build_object('name_bn', i.name_bn, 'name_en', i.name_en)
                     from public.sale_items i where i.sale_id = x.id order by i.id limit 1),
    'items', case when with_items then coalesce((
      select jsonb_agg(jsonb_build_object(
               'product_id', i.product_id, 'name_bn', i.name_bn, 'name_en', i.name_en,
               'unit_bn', i.unit_bn, 'unit_en', i.unit_en, 'qty', i.qty, 'unit_price', i.unit_price,
               'unit_cost', case when private.has_permission('reports.view') then i.unit_cost end)
             order by i.id)
        from public.sale_items i where i.sale_id = x.id), '[]'::jsonb) end);
$$;

-- Bills made between two shop days, newest first.
create or replace function public.recent_sales(p_from date, p_to date)
returns jsonb
language plpgsql
stable
security definer
set search_path = ''
as $$
begin
  perform private.require_any(array['sales.create', 'reports.view']);
  return coalesce((
    select jsonb_agg(private.sale_json(x, false) order by x.created_at desc)
      from (select * from public.sales
             where created_at >= (p_from::timestamp at time zone 'Asia/Kolkata')
               and created_at < ((p_to + 1)::timestamp at time zone 'Asia/Kolkata')
             order by created_at desc limit 500) x), '[]'::jsonb);
end;
$$;

create or replace function public.sale_detail(p_id bigint)
returns jsonb
language plpgsql
stable
security definer
set search_path = ''
as $$
declare
  v_sale public.sales;
begin
  perform private.require_any(array['sales.create', 'reports.view']);
  select * into v_sale from public.sales where id = p_id;
  if v_sale.id is null then
    raise exception 'No bill %', p_id using errcode = 'P0002';
  end if;
  return private.sale_json(v_sale, true);
end;
$$;

-- 8. Reports for two shop days (at most about a year). Expenses come off the gross profit.
create or replace function public.sales_report(p_from date, p_to date)
returns jsonb
language plpgsql
stable
security definer
set search_path = ''
as $$
declare
  v_from timestamptz;
  v_to timestamptz;
begin
  perform private.require_any(array['reports.view']);
  if p_from is null or p_to is null or p_to < p_from or p_to - p_from > 400 then
    raise exception 'Pick a range of up to a year' using errcode = '22023';
  end if;
  v_from := p_from::timestamp at time zone 'Asia/Kolkata';
  v_to := (p_to + 1)::timestamp at time zone 'Asia/Kolkata';
  return (
    with s as (
      select * from public.sales where status = 'done' and created_at >= v_from and created_at < v_to
    ), lines as (
      select i.* from public.sale_items i join s on s.id = i.sale_id
    ), e as (
      select * from public.expenses where expense_date between p_from and p_to
    )
    select jsonb_build_object(
      'sales', coalesce((select sum(total) from s), 0),
      'bills', (select count(*) from s),
      'discount', coalesce((select sum(discount) from s), 0),
      'cost', coalesce((select sum(cost_total) from s), 0),
      'gross_profit', coalesce((select sum(total - cost_total) from s), 0),
      'expenses', coalesce((select sum(amount) from e), 0),
      'net_profit', coalesce((select sum(total - cost_total) from s), 0) - coalesce((select sum(amount) from e), 0),
      'cash', coalesce((select sum(cash_amount) from s), 0),
      'upi', coalesce((select sum(upi_amount) from s), 0),
      'due', coalesce((select sum(due_amount) from s), 0),
      'uncosted_lines', (select count(*) from lines where unit_cost is null),
      'by_day', (
        select jsonb_agg(jsonb_build_object('day', to_char(d.day, 'YYYY-MM-DD'),
                                            'sales', coalesce(t.sales, 0), 'profit', coalesce(t.profit, 0)) order by d.day)
          from (select generate_series(p_from, p_to, interval '1 day')::date as day) d
          left join (select (created_at at time zone 'Asia/Kolkata')::date as day,
                            sum(total) as sales, sum(total - cost_total) as profit
                       from s group by 1) t on t.day = d.day),
      'top', coalesce((
        select jsonb_agg(jsonb_build_object('product_id', x.product_id, 'name_bn', x.name_bn, 'name_en', x.name_en,
                                            'unit_bn', x.unit_bn, 'unit_en', x.unit_en, 'qty', x.qty,
                                            'sales', x.sales, 'profit', x.profit) order by x.sales desc)
          from (select product_id, min(name_bn) as name_bn, min(name_en) as name_en,
                       min(unit_bn) as unit_bn, min(unit_en) as unit_en, sum(qty) as qty,
                       sum(round(qty * unit_price, 2)) as sales,
                       sum(round(qty * unit_price, 2) - round(qty * coalesce(unit_cost, 0), 2)) as profit
                  from lines group by product_id order by sales desc limit 10) x), '[]'::jsonb),
      'slow', coalesce((
        select jsonb_agg(jsonb_build_object('product_id', x.id, 'name_bn', x.name_bn, 'name_en', x.name_en,
                                            'unit_bn', x.unit_bn, 'unit_en', x.unit_en, 'qty', x.qty,
                                            'value', x.value, 'last_sale_at', x.last_sale) order by x.value desc)
          from (select p.id, p.name_bn, p.name_en, p.unit_bn, p.unit_en, st.qty, round(st.qty * st.avg_cost, 2) as value,
                       (select max(m.created_at) from public.stock_movements m where m.product_id = p.id and m.kind = 'sale') as last_sale
                  from public.products p join public.product_stock st on st.product_id = p.id
                 where p.status = 'active' and st.tracked and st.qty > 0
                   and not exists (select 1 from public.stock_movements m where m.product_id = p.id and m.kind = 'sale'
                                    and m.created_at >= now() - interval '60 days')
                 order by value desc limit 20) x), '[]'::jsonb),
      'stock_value', coalesce((select sum(round(st.qty * st.avg_cost, 2)) from public.product_stock st
                                 join public.products p on p.id = st.product_id
                                where st.tracked and st.qty > 0 and p.status = 'active'), 0),
      'expenses_by_category', coalesce((
        select jsonb_agg(jsonb_build_object('category', c.category, 'amount', c.amount) order by c.amount desc)
          from (select category, sum(amount) as amount from e group by category) c), '[]'::jsonb)
    ));
end;
$$;

-- Every bill line between two shop days, for the spreadsheet download.
create or replace function public.sales_lines(p_from date, p_to date)
returns jsonb
language plpgsql
stable
security definer
set search_path = ''
as $$
begin
  perform private.require_any(array['reports.view']);
  if p_from is null or p_to is null or p_to < p_from or p_to - p_from > 400 then
    raise exception 'Pick a range of up to a year' using errcode = '22023';
  end if;
  return coalesce((
    select jsonb_agg(jsonb_build_object(
             'bill', s.id, 'at', s.created_at, 'customer', s.customer_name, 'phone', s.customer_phone,
             'name_bn', i.name_bn, 'name_en', i.name_en, 'unit_bn', i.unit_bn, 'unit_en', i.unit_en,
             'qty', i.qty, 'unit_price', i.unit_price, 'unit_cost', i.unit_cost,
             'discount', s.discount, 'total', s.total, 'cash', s.cash_amount, 'upi', s.upi_amount, 'due', s.due_amount)
           order by s.created_at, i.id)
      from public.sales s join public.sale_items i on i.sale_id = s.id
     where s.status = 'done'
       and s.created_at >= (p_from::timestamp at time zone 'Asia/Kolkata')
       and s.created_at < ((p_to + 1)::timestamp at time zone 'Asia/Kolkata')), '[]'::jsonb);
end;
$$;

-- 9. Expenses.
-- p: {client_id, expense_date, category, amount, paid_from, note}
create or replace function public.add_expense(p jsonb)
returns bigint
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_id bigint;
  v_client uuid := nullif(p ->> 'client_id', '')::uuid;
begin
  perform private.require_any(array['cash.manage']);
  if v_client is not null then
    select id into v_id from public.expenses where client_id = v_client;
    if v_id is not null then
      return v_id;
    end if;
  end if;
  insert into public.expenses (client_id, expense_date, category, amount, paid_from, note)
  values (v_client, coalesce(nullif(p ->> 'expense_date', '')::date, private.shop_today()), p ->> 'category',
          (p ->> 'amount')::numeric, coalesce(nullif(p ->> 'paid_from', ''), 'cash'), nullif(btrim(p ->> 'note'), ''))
  returning id into v_id;
  return v_id;
end;
$$;

create or replace function public.delete_expense(p_id bigint)
returns void
language plpgsql
security definer
set search_path = ''
as $$
begin
  perform private.require_any(array['cash.manage']);
  delete from public.expenses where id = p_id;
end;
$$;

create or replace function public.expenses_list(p_from date, p_to date)
returns jsonb
language plpgsql
stable
security definer
set search_path = ''
as $$
begin
  perform private.require_any(array['cash.manage', 'reports.view']);
  return coalesce((
    select jsonb_agg(jsonb_build_object('id', x.id, 'expense_date', x.expense_date, 'category', x.category,
                                        'amount', x.amount, 'paid_from', x.paid_from, 'note', x.note,
                                        'by', private.admin_email(x.created_by), 'at', x.created_at)
           order by x.expense_date desc, x.id desc)
      from public.expenses x where x.expense_date between p_from and p_to), '[]'::jsonb);
end;
$$;

-- 10. Daily cash close. Expected cash = opening + cash sales - cash expenses - cash paid for stock.
create or replace function private.cash_figures(p_date date)
returns jsonb
language sql
stable
security definer
set search_path = ''
as $$
  select jsonb_build_object(
    'cash_sales', coalesce((select sum(cash_amount) from public.sales
                             where status = 'done'
                               and created_at >= (p_date::timestamp at time zone 'Asia/Kolkata')
                               and created_at < ((p_date + 1)::timestamp at time zone 'Asia/Kolkata')), 0),
    'cash_expenses', coalesce((select sum(amount) from public.expenses where expense_date = p_date and paid_from = 'cash'), 0),
    'cash_purchases', coalesce((select sum(paid) from public.purchases where purchase_date = p_date and paid_from = 'cash'), 0),
    'upi_sales', coalesce((select sum(upi_amount) from public.sales
                            where status = 'done'
                              and created_at >= (p_date::timestamp at time zone 'Asia/Kolkata')
                              and created_at < ((p_date + 1)::timestamp at time zone 'Asia/Kolkata')), 0),
    'bills', (select count(*) from public.sales
               where status = 'done'
                 and created_at >= (p_date::timestamp at time zone 'Asia/Kolkata')
                 and created_at < ((p_date + 1)::timestamp at time zone 'Asia/Kolkata')));
$$;

create or replace function public.cash_day(p_date date default null)
returns jsonb
language plpgsql
stable
security definer
set search_path = ''
as $$
declare
  v_date date := coalesce(p_date, private.shop_today());
  v_close public.cash_closes;
  v_prev public.cash_closes;
  v_fig jsonb;
  v_opening numeric;
begin
  perform private.require_any(array['cash.manage']);
  select * into v_close from public.cash_closes where close_date = v_date;
  select * into v_prev from public.cash_closes where close_date < v_date order by close_date desc limit 1;
  v_fig := private.cash_figures(v_date);
  v_opening := coalesce(v_close.opening_cash, v_prev.counted, 0);
  return v_fig || jsonb_build_object(
    'date', v_date,
    'opening', v_opening,
    'expected', v_opening + (v_fig ->> 'cash_sales')::numeric - (v_fig ->> 'cash_expenses')::numeric - (v_fig ->> 'cash_purchases')::numeric,
    'previous_close_date', v_prev.close_date,
    'close', case when v_close.close_date is null then null else jsonb_build_object(
      'counted', v_close.counted, 'expected', v_close.expected, 'difference', v_close.difference,
      'note', v_close.note, 'by', private.admin_email(v_close.closed_by), 'at', v_close.closed_at) end);
end;
$$;

-- Saves (or saves again) the count for a day.
create or replace function public.close_cash_day(p_date date, p_opening numeric, p_counted numeric, p_note text default null)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_fig jsonb;
  v_expected numeric;
begin
  perform private.require_any(array['cash.manage']);
  if p_date is null or p_date > private.shop_today() then
    raise exception 'Pick today or an earlier day' using errcode = '22023';
  end if;
  if p_opening is null or p_opening < 0 or p_counted is null or p_counted < 0 then
    raise exception 'Enter the opening cash and the cash counted' using errcode = '22023';
  end if;
  v_fig := private.cash_figures(p_date);
  v_expected := p_opening + (v_fig ->> 'cash_sales')::numeric - (v_fig ->> 'cash_expenses')::numeric - (v_fig ->> 'cash_purchases')::numeric;
  insert into public.cash_closes (close_date, opening_cash, cash_sales, cash_expenses, cash_purchases, expected, counted, difference, note, closed_by, closed_at)
  values (p_date, p_opening, (v_fig ->> 'cash_sales')::numeric, (v_fig ->> 'cash_expenses')::numeric,
          (v_fig ->> 'cash_purchases')::numeric, v_expected, p_counted, p_counted - v_expected, nullif(btrim(p_note), ''), auth.uid(), now())
  on conflict (close_date) do update
    set opening_cash = excluded.opening_cash, cash_sales = excluded.cash_sales, cash_expenses = excluded.cash_expenses,
        cash_purchases = excluded.cash_purchases, expected = excluded.expected, counted = excluded.counted,
        difference = excluded.difference, note = excluded.note, closed_by = excluded.closed_by, closed_at = excluded.closed_at;
  return public.cash_day(p_date);
end;
$$;

-- Recent closes, for the history list under the cash close.
create or replace function public.cash_closes_list(p_limit integer default 30)
returns jsonb
language plpgsql
stable
security definer
set search_path = ''
as $$
begin
  perform private.require_any(array['cash.manage']);
  return coalesce((
    select jsonb_agg(jsonb_build_object('date', c.close_date, 'opening', c.opening_cash, 'expected', c.expected,
                                        'counted', c.counted, 'difference', c.difference, 'note', c.note,
                                        'by', private.admin_email(c.closed_by)) order by c.close_date desc)
      from (select * from public.cash_closes order by close_date desc limit greatest(1, least(coalesce(p_limit, 30), 366))) c), '[]'::jsonb);
end;
$$;

-- 11. Who may call what. Private helpers are for the functions above only.
revoke execute on function private.shop_today() from public, anon, authenticated;
revoke execute on function private.require_any(text[]) from public, anon, authenticated;
revoke execute on function private.stock_label(numeric, numeric) from public, anon, authenticated;
revoke execute on function private.keep_counted_stock_label() from public, anon, authenticated;
revoke execute on function private.apply_stock_label(text) from public, anon, authenticated;
revoke execute on function private.lock_stock(text) from public, anon, authenticated;
revoke execute on function private.move_stock(text, text, numeric, numeric, numeric, text, bigint, text) from public, anon, authenticated;
revoke execute on function private.admin_email(uuid) from public, anon, authenticated;
revoke execute on function private.sale_json(public.sales, boolean) from public, anon, authenticated;
revoke execute on function private.cash_figures(date) from public, anon, authenticated;

do $$
declare f text;
begin
  foreach f in array array[
    'public.inventory_list(text)', 'public.product_ledger(text, integer)', 'public.adjust_stock(text, text, numeric, text)',
    'public.set_stock_settings(text, numeric, text, numeric)', 'public.assign_barcodes()',
    'public.record_purchase(jsonb)', 'public.supplier_list()', 'public.recent_purchases(date, date)',
    'public.record_sale(jsonb)', 'public.void_sale(bigint, text)', 'public.recent_sales(date, date)',
    'public.sale_detail(bigint)', 'public.sales_report(date, date)', 'public.sales_lines(date, date)',
    'public.add_expense(jsonb)', 'public.delete_expense(bigint)', 'public.expenses_list(date, date)',
    'public.cash_day(date)', 'public.close_cash_day(date, numeric, numeric, text)', 'public.cash_closes_list(integer)']
  loop
    execute format('revoke execute on function %s from public, anon', f);
    execute format('grant execute on function %s to authenticated', f);
  end loop;
end $$;
