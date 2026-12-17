-- The admin dashboard also shows enquiries left unanswered for three hours, a bar for each of
-- the last seven days, and the products that are running out. Older apps ignore the new keys.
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
    'enquiries_waiting', (select count(*) from public.enquiries where status = 'new' and created_at < now() - interval '3 hours'),
    'products_active', (select count(*) from public.products where status = 'active'),
    'products_low', (select count(*) from public.products where status = 'active' and stock = 'low'),
    'products_out', (select count(*) from public.products where status = 'active' and stock = 'out_of_stock'),
    'top_enquired', coalesce((
      select jsonb_agg(jsonb_build_object('name', t.product_name, 'count', t.n) order by t.n desc)
        from (select product_name, count(*) as n from public.enquiries
               where product_name is not null and created_at >= now() - interval '30 days'
               group by product_name order by n desc limit 5) t), '[]'::jsonb),
    'week_days', (
      select jsonb_agg(jsonb_build_object('day', to_char(d.day, 'YYYY-MM-DD'), 'count', coalesce(c.n, 0)) order by d.day)
        from (select ((now() at time zone 'Asia/Kolkata')::date - g) as day from generate_series(0, 6) as g) d
        left join (select (created_at at time zone 'Asia/Kolkata')::date as day, count(*) as n
                     from public.enquiries
                    where created_at >= now() - interval '8 days'
                    group by 1) c on c.day = d.day),
    'low_stock', coalesce((
      select jsonb_agg(jsonb_build_object('id', p.id, 'category_id', p.category_id, 'name_bn', p.name_bn,
                                          'name_en', p.name_en, 'stock', p.stock) order by p.rank, p.sort_order)
        from (select id, category_id, name_bn, name_en, stock, sort_order,
                     case when stock = 'out_of_stock' then 0 else 1 end as rank
                from public.products
               where status = 'active' and stock in ('low', 'out_of_stock')
               order by rank, sort_order
               limit 5) p), '[]'::jsonb)
  );
$$;
revoke execute on function public.admin_dashboard() from public, anon;
grant execute on function public.admin_dashboard() to authenticated;
