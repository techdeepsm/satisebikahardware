-- Stock in remembers: each product's last purchase cost, and each supplier's last bill, so
-- the admin app can fill in costs, warn when a cost went up and repeat a supplier's last bill.
-- Mirrored in the demo schema (docs/DEMO.md).
create or replace function public.purchase_memory()
returns jsonb
language plpgsql
stable
security definer
set search_path = ''
as $$
begin
  perform private.require_any(array['purchases.create']);
  return jsonb_build_object(
    'last_costs', coalesce((
      select jsonb_agg(jsonb_build_object('product_id', x.product_id, 'unit_cost', x.unit_cost, 'purchase_date', x.purchase_date))
        from (select distinct on (i.product_id) i.product_id, i.unit_cost, p.purchase_date
                from public.purchase_items i join public.purchases p on p.id = i.purchase_id
               order by i.product_id, p.purchase_date desc, p.id desc, i.id desc) x), '[]'::jsonb),
    'last_by_supplier', coalesce((
      select jsonb_agg(jsonb_build_object(
               'supplier_name', y.supplier_name, 'purchase_date', y.purchase_date,
               'lines', coalesce((select jsonb_agg(jsonb_build_object('product_id', i.product_id, 'qty', i.qty, 'unit_cost', i.unit_cost) order by i.id)
                                    from public.purchase_items i where i.purchase_id = y.id), '[]'::jsonb)))
        from (select distinct on (lower(btrim(supplier_name))) id, supplier_name, purchase_date
                from public.purchases
               where supplier_name is not null and btrim(supplier_name) <> ''
               order by lower(btrim(supplier_name)), purchase_date desc, id desc
               limit 200) y), '[]'::jsonb));
end;
$$;
revoke all on function public.purchase_memory() from public, anon;
grant execute on function public.purchase_memory() to authenticated;

create or replace function demo.purchase_memory()
returns jsonb
language plpgsql
stable
security definer
set search_path = ''
as $$
begin
  perform demo_private.require_any(array['purchases.create']);
  return jsonb_build_object(
    'last_costs', coalesce((
      select jsonb_agg(jsonb_build_object('product_id', x.product_id, 'unit_cost', x.unit_cost, 'purchase_date', x.purchase_date))
        from (select distinct on (i.product_id) i.product_id, i.unit_cost, p.purchase_date
                from demo.purchase_items i join demo.purchases p on p.id = i.purchase_id
               order by i.product_id, p.purchase_date desc, p.id desc, i.id desc) x), '[]'::jsonb),
    'last_by_supplier', coalesce((
      select jsonb_agg(jsonb_build_object(
               'supplier_name', y.supplier_name, 'purchase_date', y.purchase_date,
               'lines', coalesce((select jsonb_agg(jsonb_build_object('product_id', i.product_id, 'qty', i.qty, 'unit_cost', i.unit_cost) order by i.id)
                                    from demo.purchase_items i where i.purchase_id = y.id), '[]'::jsonb)))
        from (select distinct on (lower(btrim(supplier_name))) id, supplier_name, purchase_date
                from demo.purchases
               where supplier_name is not null and btrim(supplier_name) <> ''
               order by lower(btrim(supplier_name)), purchase_date desc, id desc
               limit 200) y), '[]'::jsonb));
end;
$$;
revoke all on function demo.purchase_memory() from public, anon;
grant execute on function demo.purchase_memory() to authenticated;
