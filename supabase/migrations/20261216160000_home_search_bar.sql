-- The search bar at the top of Home (drawn by the catalogue feature).
insert into public.home_sections (id, type, sort_order, options)
values ('s-search', 'search_bar', 0, '{}')
on conflict (id) do nothing;
