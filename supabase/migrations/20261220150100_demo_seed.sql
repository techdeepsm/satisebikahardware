-- Sample data for the demo space, the demo login, and a "reset demo data" action.
--
-- demo_private.reset_demo_data(actor) empties the demo space and fills it again with a
-- month of believable shop activity: 8 categories, 36 products with stock and costs, two
-- supplier bills, about 200 sales bills, expenses, closed cash days, enquiries, banners and
-- notices. Everything goes through the same functions the app uses, acting as [actor], so
-- stock, costs, profit and cash all add up. Then the dates are moved back across the month.
--
-- The demo login is the username "demo" (stored as u.demo@login.satisebika.invalid). When
-- that login is created in Supabase Auth, it is made Owner of the demo space and the sample
-- data is filled in. It is never added to public.admins.

create or replace function demo_private.act_as(p_user uuid)
returns void
language sql
set search_path = ''
as $$
  select set_config('request.jwt.claim.sub', p_user::text, true),
         set_config('request.jwt.claim.role', 'authenticated', true),
         set_config('request.jwt.claims', jsonb_build_object('sub', p_user, 'role', 'authenticated')::text, true);
$$;

create or replace function demo_private.reset_demo_data(p_actor uuid)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_now timestamptz := now();
  v_today date := (now() at time zone 'Asia/Kolkata')::date;
  v_day date;
  v_ts timestamptz;
  v_bills integer;
  v_items jsonb;
  v_lines integer;
  v_total numeric;
  v_disc numeric;
  v_cash numeric;
  v_upi numeric;
  v_due numeric;
  v_res jsonb;
  v_id bigint;
  v_made integer := 0;
  v_fig jsonb;
  v_expected numeric;
  v_pick record;
  v_qty numeric;
  v_customer text;
  i integer;
  j integer;
  v_customers text[] := array['Rakesh Das', 'Sumon Ghosh', 'Priya Mondal', 'Anil Saha', 'Bapi Sarkar', 'Tapas Roy',
                              'Mitali Paul', 'Subrata Dey', 'Gopal Contractor', 'Shib Shankar Electricals'];
begin
  if p_actor is null or not exists (select 1 from demo.admins where user_id = p_actor and active) then
    raise exception 'Only a demo admin can reset the demo' using errcode = '42501';
  end if;
  perform demo_private.act_as(p_actor);
  perform setseed(0.42);

  -- 1. Empty the demo space (bill numbers start again at 1). Logins and roles stay.
  truncate demo.sale_items, demo.sales, demo.purchase_items, demo.purchases, demo.suppliers,
           demo.stock_movements, demo.product_stock, demo.expenses, demo.cash_closes,
           demo.enquiries, demo.banners, demo.notices, demo.product_variants, demo.products,
           demo.categories, demo.staff_join_codes, demo.staff_invites, demo.audit_log
    restart identity cascade;
  delete from demo.admins where user_id <> p_actor;
  update demo.admins set role_id = 'owner', active = true where user_id = p_actor;
  delete from demo.roles where id not in ('owner', 'staff');
  insert into demo.roles (id, name_bn, name_en, permissions, is_system)
  select id, name_bn, name_en, permissions, is_system from public.roles where id in ('owner', 'staff')
  on conflict (id) do update set name_bn = excluded.name_bn, name_en = excluded.name_en,
    permissions = excluded.permissions, is_system = excluded.is_system;

  -- Shop settings, home layout and feature switches: the same as the real shop.
  delete from demo.store_settings;
  insert into demo.store_settings select * from public.store_settings;
  delete from demo.home_sections;
  insert into demo.home_sections select * from public.home_sections;
  delete from demo.feature_flags;
  insert into demo.feature_flags select * from public.feature_flags;
  insert into demo.content_version (id, version, changed_at) values (1, 1, now())
  on conflict (id) do update set version = demo.content_version.version + 1, changed_at = now();

  -- 2. Categories and products.
  insert into demo.categories (id, name_bn, name_en, sort_order) values
    ('pipes', 'পাইপ ও ফিটিংস', 'Pipes & Fittings', 10),
    ('sanitary', 'কল ও স্যানিটারি', 'Taps & Sanitary', 20),
    ('electrical', 'ইলেকট্রিক্যাল', 'Electrical', 30),
    ('paint', 'রং ও রঙের সরঞ্জাম', 'Paint & Supplies', 40),
    ('tools', 'যন্ত্রপাতি', 'Hand Tools', 50),
    ('cement', 'সিমেন্ট ও রড', 'Cement & Steel', 60),
    ('fasteners', 'নাট, বোল্ট ও স্ক্রু', 'Nuts, Bolts & Screws', 70),
    ('tanks', 'জলের ট্যাঙ্ক', 'Water Tanks', 80);

  drop table if exists pg_temp.demo_catalogue;
  create temporary table pg_temp.demo_catalogue (
    n integer, id text, cat text, name_bn text, name_en text, brand text, unit_bn text, unit_en text,
    price numeric, cost numeric, opening numeric, reorder numeric, featured boolean, max_qty integer, weight integer
  ) on commit drop;
  insert into pg_temp.demo_catalogue values
    (1, 'p01', 'pipes', 'পিভিসি পাইপ ১ ইঞ্চি (৬ মিটার)', 'PVC Pipe 1 inch (6 m)', 'Supreme', 'পিস', 'piece', 420, 360, 70, 15, true, 6, 8),
    (2, 'p02', 'pipes', 'সিপিভিসি পাইপ ¾ ইঞ্চি (৩ মিটার)', 'CPVC Pipe 3/4 inch (3 m)', 'Astral', 'পিস', 'piece', 310, 262, 55, 12, false, 5, 6),
    (3, 'p03', 'pipes', 'পিভিসি এলবো ১ ইঞ্চি', 'PVC Elbow 1 inch', 'Supreme', 'পিস', 'piece', 18, 12, 300, 60, false, 12, 9),
    (4, 'p04', 'pipes', 'পিভিসি টি ১ ইঞ্চি', 'PVC Tee 1 inch', 'Supreme', 'পিস', 'piece', 22, 15, 260, 50, false, 10, 7),
    (5, 'p05', 'pipes', 'জিআই পাইপ ½ ইঞ্চি (৬ মিটার)', 'GI Pipe 1/2 inch (6 m)', 'Tata', 'পিস', 'piece', 780, 690, 25, 8, false, 3, 3),
    (6, 'p06', 'pipes', 'পিভিসি সলভেন্ট সিমেন্ট ১০০ মিলি', 'PVC Solvent Cement 100 ml', 'Astral', 'কৌটো', 'tin', 95, 72, 90, 20, false, 3, 7),
    (7, 'p07', 'pipes', 'টেফলন টেপ', 'Teflon Tape', '', 'পিস', 'piece', 15, 8, 400, 80, false, 10, 9),
    (8, 's01', 'sanitary', 'বিব কক (পিতল)', 'Bib Cock (brass)', 'Jaquar', 'পিস', 'piece', 640, 520, 30, 8, true, 2, 5),
    (9, 's02', 'sanitary', 'পিলার কল', 'Pillar Tap', 'Cera', 'পিস', 'piece', 890, 720, 18, 6, false, 2, 3),
    (10, 's03', 'sanitary', 'হেলথ ফসেট সেট', 'Health Faucet Set', 'Hindware', 'সেট', 'set', 750, 590, 20, 6, false, 1, 4),
    (11, 's04', 'sanitary', 'ওয়াশ বেসিন (সাদা)', 'Wash Basin (white)', 'Cera', 'পিস', 'piece', 1850, 1480, 8, 3, true, 1, 2),
    (12, 's05', 'sanitary', 'শাওয়ার হেড ৪ ইঞ্চি', 'Shower Head 4 inch', 'Jaquar', 'পিস', 'piece', 520, 410, 22, 6, false, 1, 3),
    (13, 's06', 'sanitary', 'ফ্লাশ ট্যাঙ্ক (পিভিসি)', 'Flush Tank (PVC)', 'Parryware', 'পিস', 'piece', 1350, 1090, 6, 3, false, 1, 1),
    (14, 'e01', 'electrical', 'তামার তার ১.৫ বর্গ মিমি (৯০ মিটার)', 'Copper Wire 1.5 sq mm (90 m)', 'Havells', 'কয়েল', 'coil', 1650, 1380, 20, 6, true, 2, 4),
    (15, 'e02', 'electrical', 'মডুলার সুইচ ৬এ', 'Modular Switch 6A', 'Anchor', 'পিস', 'piece', 45, 31, 220, 40, false, 10, 8),
    (16, 'e03', 'electrical', 'এলইডি বাল্ব ৯ ওয়াট', 'LED Bulb 9W', 'Philips', 'পিস', 'piece', 110, 78, 160, 30, true, 6, 9),
    (17, 'e04', 'electrical', 'এমসিবি ১৬এ', 'MCB 16A', 'Havells', 'পিস', 'piece', 285, 220, 40, 10, false, 3, 4),
    (18, 'e05', 'electrical', 'সিলিং ফ্যান ১২০০ মিমি', 'Ceiling Fan 1200 mm', 'Crompton', 'পিস', 'piece', 2350, 1980, 9, 3, true, 1, 2),
    (19, 'e06', 'electrical', 'পিভিসি ইনসুলেশন টেপ', 'PVC Insulation Tape', 'Anchor', 'পিস', 'piece', 20, 12, 260, 50, false, 6, 8),
    (20, 'c01', 'paint', 'ইন্টেরিয়র ইমালশন ৪ লিটার', 'Interior Emulsion 4 L', 'Asian Paints', 'বালতি', 'bucket', 1280, 1050, 24, 6, true, 2, 4),
    (21, 'c02', 'paint', 'এক্সটেরিয়র ইমালশন ১০ লিটার', 'Exterior Emulsion 10 L', 'Berger', 'বালতি', 'bucket', 3650, 3080, 10, 3, false, 1, 2),
    (22, 'c03', 'paint', 'ওয়াল পুটি ২০ কেজি', 'Wall Putty 20 kg', 'Birla', 'বস্তা', 'bag', 780, 640, 30, 8, false, 3, 4),
    (23, 'c04', 'paint', 'রঙের ব্রাশ ৩ ইঞ্চি', 'Paint Brush 3 inch', '', 'পিস', 'piece', 85, 55, 60, 15, false, 3, 5),
    (24, 'c05', 'paint', 'এনামেল রং ১ লিটার', 'Enamel Paint 1 L', 'Asian Paints', 'কৌটো', 'tin', 390, 315, 35, 10, false, 2, 4),
    (25, 't01', 'tools', 'হাতুড়ি ৫০০ গ্রাম', 'Hammer 500 g', 'Taparia', 'পিস', 'piece', 340, 260, 15, 5, false, 1, 2),
    (26, 't02', 'tools', 'স্ক্রু ড্রাইভার সেট (৬টি)', 'Screwdriver Set (6 pcs)', 'Stanley', 'সেট', 'set', 450, 345, 12, 4, false, 1, 2),
    (27, 't03', 'tools', 'মাপার ফিতে ৫ মিটার', 'Measuring Tape 5 m', 'Stanley', 'পিস', 'piece', 260, 190, 20, 6, false, 1, 3),
    (28, 't04', 'tools', 'ড্রিল মেশিন ১৩ মিমি', 'Drill Machine 13 mm', 'Bosch', 'পিস', 'piece', 3450, 2900, 4, 2, true, 1, 1),
    (29, 'm01', 'cement', 'সিমেন্ট ওপিসি ৫৩ (৫০ কেজি)', 'Cement OPC 53 (50 kg)', 'UltraTech', 'বস্তা', 'bag', 420, 385, 220, 50, true, 15, 8),
    (30, 'm02', 'cement', 'টিএমটি রড ১০ মিমি', 'TMT Bar 10 mm', 'Shyam Steel', 'কেজি', 'kg', 68, 61, 1600, 300, false, 120, 5),
    (31, 'm03', 'cement', 'সাদা সিমেন্ট ১ কেজি', 'White Cement 1 kg', 'Birla White', 'প্যাকেট', 'packet', 55, 42, 60, 15, false, 4, 4),
    (32, 'f01', 'fasteners', 'কাঠের স্ক্রু ১ ইঞ্চি (১০০টি)', 'Wood Screw 1 inch (box of 100)', '', 'বাক্স', 'box', 120, 85, 60, 15, false, 2, 4),
    (33, 'f02', 'fasteners', 'নাট বোল্ট ৮ মিমি (১ কেজি)', 'Nut Bolt 8 mm (1 kg)', '', 'কেজি', 'kg', 180, 135, 40, 10, false, 2, 3),
    (34, 'f03', 'fasteners', 'ওয়াল প্লাগ ৬ মিমি (৫০টি)', 'Wall Plug 6 mm (pack of 50)', '', 'প্যাকেট', 'pack', 40, 26, 80, 20, false, 3, 5),
    (35, 'w01', 'tanks', 'জলের ট্যাঙ্ক ৫০০ লিটার', 'Water Tank 500 L', 'Sintex', 'পিস', 'piece', 4200, 3600, 6, 2, true, 1, 1),
    (36, 'w02', 'tanks', 'জলের ট্যাঙ্ক ১০০০ লিটার', 'Water Tank 1000 L', 'Sintex', 'পিস', 'piece', 7800, 6750, 4, 2, false, 1, 1);

  insert into demo.products (id, category_id, name_bn, name_en, brand, unit_bn, unit_en, price, show_price, featured, sort_order)
  select id, cat, name_bn, name_en, nullif(brand, ''), unit_bn, unit_en, price, true, featured, n * 10 from pg_temp.demo_catalogue;

  -- 3. Opening stock: one big supplier bill per supplier, 32 days ago.
  for v_pick in
    select s.supplier, s.cats, s.invoice from (values
      ('Kolkata Pipe House', array['pipes', 'sanitary', 'tanks'], 'KPH/2291'),
      ('Banerjee Electricals', array['electrical', 'tools', 'fasteners'], 'BE-1187'),
      ('Maa Tara Traders', array['paint', 'cement'], 'MTT/0456')) s(supplier, cats, invoice)
  loop
    select jsonb_agg(jsonb_build_object('product_id', id, 'qty', opening, 'unit_cost', cost) order by n)
      into v_items from pg_temp.demo_catalogue where cat = any (v_pick.cats);
    v_res := demo.record_purchase(jsonb_build_object(
      'supplier_name', v_pick.supplier, 'invoice_no', v_pick.invoice, 'purchase_date', v_today - 32,
      'paid', 0, 'paid_from', 'other', 'items', v_items));
    v_id := (v_res ->> 'id')::bigint;
    update demo.purchases set paid = total, created_at = ((v_today - 32)::timestamp + time '11:30') at time zone 'Asia/Kolkata'
     where id = v_id;
    update demo.stock_movements set created_at = ((v_today - 32)::timestamp + time '11:30') at time zone 'Asia/Kolkata'
     where ref_type = 'purchase' and ref_id = v_id;
  end loop;

  update demo.product_stock s set reorder_level = c.reorder from pg_temp.demo_catalogue c where c.id = s.product_id;
  perform demo.assign_barcodes();

  -- 4. A month of sales bills, oldest first. Restock the fast sellers half way through.
  for v_day in select d::date from generate_series(v_today - 30, v_today, interval '1 day') d loop
    if v_day = v_today - 15 then
      select jsonb_agg(jsonb_build_object('product_id', id, 'qty', ceil(opening * 0.6), 'unit_cost', cost) order by n)
        into v_items from pg_temp.demo_catalogue where weight >= 7;
      v_res := demo.record_purchase(jsonb_build_object(
        'supplier_name', 'Kolkata Pipe House', 'invoice_no', 'KPH/2364', 'purchase_date', v_day,
        'paid', 5000, 'paid_from', 'cash', 'note', 'Balance by bank transfer', 'items', v_items));
      v_id := (v_res ->> 'id')::bigint;
      update demo.purchases set created_at = (v_day::timestamp + time '10:15') at time zone 'Asia/Kolkata' where id = v_id;
      update demo.stock_movements set created_at = (v_day::timestamp + time '10:15') at time zone 'Asia/Kolkata'
       where ref_type = 'purchase' and ref_id = v_id;
    end if;

    v_bills := 4 + floor(random() * 6)::integer;
    if extract(isodow from v_day) = 7 then
      v_bills := 2 + floor(random() * 3)::integer;
    end if;
    for i in 1..v_bills loop
      if v_day = v_today then
        v_ts := v_now - make_interval(mins => (v_bills - i + 1) * 35);
        continue when v_ts < (v_today::timestamp at time zone 'Asia/Kolkata');
      else
        v_ts := (v_day::timestamp + time '09:00' + make_interval(mins => floor((i - 1 + random()) * 690.0 / v_bills)::integer))
                at time zone 'Asia/Kolkata';
      end if;

      v_lines := 1 + floor(random() * random() * 4)::integer;
      v_items := '[]'::jsonb;
      for v_pick in
        select c.id, c.price, c.max_qty from pg_temp.demo_catalogue c
         order by -ln(1 - random()) / c.weight limit v_lines
      loop
        v_qty := 1 + floor(random() * v_pick.max_qty)::integer;
        v_items := v_items || jsonb_build_object('product_id', v_pick.id, 'qty', v_qty, 'unit_price', v_pick.price);
      end loop;
      select sum((x ->> 'qty')::numeric * (x ->> 'unit_price')::numeric) into v_total from jsonb_array_elements(v_items) x;
      v_disc := case when v_total > 1500 and random() < 0.4 then (floor(v_total * 0.02 / 10) * 10) else 0 end;
      v_total := v_total - v_disc;
      v_customer := case when v_total > 1500 or random() < 0.3 then v_customers[1 + floor(random() * array_length(v_customers, 1))::integer] end;
      v_cash := v_total; v_upi := 0; v_due := 0;
      if random() < 0.35 then
        v_upi := v_total; v_cash := 0;
      elsif v_customer is not null and v_total > 2000 and random() < 0.3 then
        v_cash := round(v_total * 0.5); v_due := v_total - v_cash;
      end if;
      begin
        v_res := demo.record_sale(jsonb_build_object('items', v_items, 'discount', v_disc, 'cash', v_cash,
          'upi', v_upi, 'due', v_due, 'customer_name', v_customer));
        v_id := (v_res ->> 'id')::bigint;
        update demo.sales set created_at = v_ts where id = v_id;
        update demo.stock_movements set created_at = v_ts where ref_type = 'sale' and ref_id = v_id;
        v_made := v_made + 1;
      exception when others then
        null; -- Not enough stock left for this mix: skip the bill.
      end;
    end loop;
  end loop;

  -- One cancelled bill, as happens in a real shop.
  select id into v_id from demo.sales where created_at < v_now - interval '3 days' order by created_at desc limit 1;
  if v_id is not null then
    perform demo.void_sale(v_id, 'Customer returned the items');
    update demo.sales set voided_at = created_at + interval '20 minutes' where id = v_id;
    update demo.stock_movements set created_at = (select created_at + interval '20 minutes' from demo.sales where id = v_id)
     where ref_type = 'sale' and ref_id = v_id and kind = 'void';
  end if;

  -- A few items running low or out, so the low stock list has something to show.
  perform demo.adjust_stock('e05', 'count', 1, 'Shelf count');
  perform demo.adjust_stock('t04', 'count', 0, 'Shelf count');
  perform demo.adjust_stock('s06', 'count', 0, 'Shelf count');
  perform demo.adjust_stock('c04', 'damage', 2, 'Bristles came off');
  update demo.stock_movements set created_at = v_now - interval '2 days' where kind in ('count', 'damage');

  -- 5. Expenses.
  for v_day in select d::date from generate_series(v_today - 30, v_today, interval '1 day') d loop
    if extract(day from v_day) = 1 then
      perform demo.add_expense(jsonb_build_object('expense_date', v_day, 'category', 'rent', 'amount', 12000, 'paid_from', 'other', 'note', 'Shop rent'));
    end if;
    if extract(day from v_day) = 10 then
      perform demo.add_expense(jsonb_build_object('expense_date', v_day, 'category', 'electricity', 'amount', 2350, 'paid_from', 'other', 'note', 'WBSEDCL bill'));
    end if;
    if extract(isodow from v_day) = 6 then
      perform demo.add_expense(jsonb_build_object('expense_date', v_day, 'category', 'wages', 'amount', 3000, 'note', 'Helper weekly wage'));
    end if;
    if extract(isodow from v_day) <> 7 and random() < 0.8 then
      perform demo.add_expense(jsonb_build_object('expense_date', v_day, 'category', 'tea_snacks', 'amount', 40 + 10 * floor(random() * 8)));
    end if;
    if random() < 0.2 then
      perform demo.add_expense(jsonb_build_object('expense_date', v_day, 'category', 'transport', 'amount', 250 + 50 * floor(random() * 8), 'note', 'Van delivery'));
    end if;
  end loop;
  perform demo.add_expense(jsonb_build_object('expense_date', v_today - 9, 'category', 'repairs', 'amount', 850, 'note', 'Shutter lock repaired'));
  update demo.expenses set created_at = (expense_date::timestamp + time '18:30') at time zone 'Asia/Kolkata';

  -- 6. Cash closed every evening except the last two days.
  for v_day in select d::date from generate_series(v_today - 30, v_today - 3, interval '1 day') d loop
    v_fig := demo_private.cash_figures(v_day);
    v_expected := 2000 + (v_fig ->> 'cash_sales')::numeric - (v_fig ->> 'cash_expenses')::numeric - (v_fig ->> 'cash_purchases')::numeric;
    if v_expected >= 0 then
      perform demo.close_cash_day(v_day, 2000::numeric, (v_expected - case when random() < 0.2 then 10 * (1 + floor(random() * 5)) else 0 end)::numeric,
                                  case when random() < 0.1 then 'Short by a little, counted twice' end::text);
      update demo.cash_closes set closed_at = (v_day::timestamp + time '20:45') at time zone 'Asia/Kolkata' where close_date = v_day;
    end if;
  end loop;

  -- 7. Customer enquiries from the shop app.
  for i in 1..22 loop
    select * into v_pick from pg_temp.demo_catalogue order by -ln(1 - random()) / weight limit 1;
    v_ts := v_now - make_interval(hours => (i * i * 1.4)::integer + 1);
    insert into demo.enquiries (id, name, phone, product_id, product_name, quantity, message, callback_time, language)
    values (gen_random_uuid(), v_customers[1 + (i % array_length(v_customers, 1))], '+9160000000' || lpad(i::text, 2, '0'),
            v_pick.id, v_pick.name_en, (1 + floor(random() * v_pick.max_qty)::integer)::text,
            (array['Is this in stock? Need it this week.', 'কী দাম পড়বে? বাড়িতে পাঠানো যাবে?', 'Please call me with the best price.',
                   'আজ বিকেলে নিতে আসব, রেখে দেবেন।', 'Need it for a new bathroom, what else will I need?'])[1 + (i % 5)],
            (array['any', 'morning', 'afternoon', 'evening'])[1 + (i % 4)], case when i % 3 = 0 then 'en' else 'bn' end)
    returning id into v_pick;
    update demo.enquiries
       set created_at = v_ts,
           status = case when i <= 4 then 'new' when i <= 10 then 'contacted' else 'closed' end,
           internal_note = case when i between 5 and 10 then 'Called, will come to the shop' when i > 10 and i % 2 = 0 then 'Bought at the counter' end,
           updated_at = v_ts + interval '2 hours'
     where id = v_pick.id;
  end loop;

  -- 8. Banners, notices and one staff member still to make their login.
  insert into demo.banners (image_url, headline_bn, headline_en, link_type, link_id, sort_order) values
    ('https://raw.githubusercontent.com/techdeepsm/satisebikahardware/main/docs/demo/banner-paint.png',
     'শীতের রং উৎসব: সব ইমালশনে ১০% ছাড়', 'Winter paint offer: 10% off all emulsions', 'category', 'paint', 10),
    ('https://raw.githubusercontent.com/techdeepsm/satisebikahardware/main/docs/demo/banner-tanks.png',
     'নতুন স্টক: সিনটেক্স জলের ট্যাঙ্ক', 'New stock: Sintex water tanks', 'category', 'tanks', 20);
  insert into demo.notices (text_bn, text_en, style) values
    ('রবিবার দোকান দুপুর ২টো পর্যন্ত খোলা', 'Open till 2 PM on Sundays', 'info'),
    ('৫০০০ টাকার বেশি কেনাকাটায় বাড়িতে ফ্রি ডেলিভারি', 'Free home delivery on orders above ₹5,000', 'success');
  perform demo.add_staff('raju', 'Raju (counter)', 'staff');

  -- The activity log starts empty, ready for whatever is done in the demo.
  truncate demo.audit_log restart identity;

  return jsonb_build_object('products', (select count(*) from demo.products), 'bills', v_made,
                            'enquiries', (select count(*) from demo.enquiries));
end;
$$;

revoke all on function demo_private.act_as(uuid) from public, anon, authenticated;
revoke all on function demo_private.reset_demo_data(uuid) from public, anon, authenticated;

-- "Reset demo data" in the app: only an owner of the demo space can call it.
create or replace function demo.reset_demo()
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
begin
  if not demo_private.has_permission('staff.manage') then
    raise exception 'Only the demo owner can reset the demo' using errcode = '42501';
  end if;
  return demo_private.reset_demo_data((select auth.uid()));
end;
$$;

revoke all on function demo.reset_demo() from public, anon;
grant execute on function demo.reset_demo() to authenticated;

-- When the demo login is created (or confirmed) in Supabase Auth, make it Owner of the demo
-- space and fill in the sample data. Any failure here must never stop the login being made.
create or replace function demo_private.enrol_demo_login()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
  if lower(new.email) <> 'u.demo@login.satisebika.invalid' or new.email_confirmed_at is null then
    return null;
  end if;
  if exists (select 1 from demo.admins where user_id = new.id) then
    return null;
  end if;
  begin
    insert into demo.admins (user_id, email, display_name, role_id, active)
    values (new.id, lower(new.email), 'Demo Owner', 'owner', true);
    perform demo_private.reset_demo_data(new.id);
  exception when others then
    raise warning 'Demo setup failed: %', sqlerrm;
  end;
  return null;
end;
$$;

revoke all on function demo_private.enrol_demo_login() from public, anon, authenticated;

create trigger on_auth_user_demo_login
  after insert or update of email_confirmed_at on auth.users
  for each row execute function demo_private.enrol_demo_login();

-- Roles the demo space starts with (the demo login needs Owner to exist).
insert into demo.roles (id, name_bn, name_en, permissions, is_system)
select id, name_bn, name_en, permissions, is_system from public.roles where id in ('owner', 'staff')
on conflict (id) do nothing;
insert into demo.content_version (id, version, changed_at) values (1, 1, now()) on conflict (id) do nothing;
