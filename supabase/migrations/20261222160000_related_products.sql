-- "Also asked" on the shop app's product page: products often on the same bill, or asked
-- about by the same phone within a day, as one product. Returns product ids only, so no
-- customer details leave the database. Mirrored in the demo schema (docs/DEMO.md).
create or replace function public.related_products(p_product_id text, p_limit int default 6)
returns table(product_id text)
language sql stable security definer set search_path = public as $$
  with bills as (
    select si2.product_id, count(*)::int as n
    from public.sale_items si1
    join public.sales s on s.id = si1.sale_id and s.status <> 'void'
    join public.sale_items si2 on si2.sale_id = si1.sale_id and si2.product_id <> si1.product_id
    where si1.product_id = p_product_id and si2.product_id is not null
    group by si2.product_id
  ), asks as (
    select e2.product_id, count(distinct e2.phone)::int as n
    from public.enquiries e1
    join public.enquiries e2 on e2.phone = e1.phone and e2.product_id <> e1.product_id
      and abs(extract(epoch from (e2.created_at - e1.created_at))) < 86400
    where e1.product_id = p_product_id and e2.product_id is not null
    group by e2.product_id
  )
  select x.product_id
  from (select * from bills union all select * from asks) x
  join public.products p on p.id = x.product_id and p.status = 'active'
  group by x.product_id
  order by sum(x.n) desc, x.product_id
  limit greatest(1, least(coalesce(p_limit, 6), 12));
$$;
revoke all on function public.related_products(text, int) from public;
grant execute on function public.related_products(text, int) to anon, authenticated;

create or replace function demo.related_products(p_product_id text, p_limit int default 6)
returns table(product_id text)
language sql stable security definer set search_path = demo as $$
  with bills as (
    select si2.product_id, count(*)::int as n
    from demo.sale_items si1
    join demo.sales s on s.id = si1.sale_id and s.status <> 'void'
    join demo.sale_items si2 on si2.sale_id = si1.sale_id and si2.product_id <> si1.product_id
    where si1.product_id = p_product_id and si2.product_id is not null
    group by si2.product_id
  ), asks as (
    select e2.product_id, count(distinct e2.phone)::int as n
    from demo.enquiries e1
    join demo.enquiries e2 on e2.phone = e1.phone and e2.product_id <> e1.product_id
      and abs(extract(epoch from (e2.created_at - e1.created_at))) < 86400
    where e1.product_id = p_product_id and e2.product_id is not null
    group by e2.product_id
  )
  select x.product_id
  from (select * from bills union all select * from asks) x
  join demo.products p on p.id = x.product_id and p.status = 'active'
  group by x.product_id
  order by sum(x.n) desc, x.product_id
  limit greatest(1, least(coalesce(p_limit, 6), 12));
$$;
revoke all on function demo.related_products(text, int) from public;
grant execute on function demo.related_products(text, int) to authenticated;
