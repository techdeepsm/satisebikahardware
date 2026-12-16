-- Starting data from the shop's own details. The owner edits all of it from the admin panel later.

insert into public.store_settings (id, name_bn, name_en, tagline_bn, tagline_en, address_bn, address_en, phone, whatsapp, weekly_hours)
values (
  1,
  'সতীসেবিকা হার্ডওয়্যার স্টোর',
  'Satisebika Hardware Store',
  'এক ছাদের নিচে নির্মাণ ও চাষাবাদের প্রয়োজনীয় সমস্ত সামগ্রী।',
  'Everything for building and farming, under one roof.',
  'বিক্রমপুর, সিমলাপাল, বাঁকুড়া, পশ্চিমবঙ্গ ৭২২১৫১',
  'Bikrampur, Simlapal, Bankura, West Bengal 722151',
  '+918967547402',
  '+918967547402',
  (select jsonb_object_agg(d, '[{"start":"08:00","end":"13:30"},{"start":"16:30","end":"20:00"}]'::jsonb)
     from unnest(array['MONDAY','TUESDAY','WEDNESDAY','THURSDAY','FRIDAY','SATURDAY','SUNDAY']) as d)
);

insert into public.categories (id, name_bn, name_en, sort_order) values
  ('construction', 'নির্মাণ সামগ্রী', 'Construction materials', 1),
  ('sanitary', 'স্যানিটারি ও পাইপ লাইন', 'Sanitary & pipeline', 2),
  ('farming', 'চাষের যন্ত্রপাতি', 'Farming tools', 3);

insert into public.products (id, category_id, name_bn, name_en, brand, unit_bn, unit_en, featured, sort_order) values
  ('acc-cement', 'construction', 'ACC সিমেন্ট', 'ACC Cement', 'ACC', 'বস্তা', 'bag', true, 1),
  ('ultratech-cement', 'construction', 'আলট্রাটেক সিমেন্ট', 'UltraTech Cement', 'UltraTech', 'বস্তা', 'bag', true, 2),
  ('shyam-steel-rod', 'construction', 'শ্যাম স্টিল রড', 'Shyam Steel Rod', 'Shyam Steel', 'কেজি', 'kg', true, 3),
  ('stone-chips', 'construction', 'স্টোন চিপস', 'Stone Chips', null, 'সিএফটি', 'cft', false, 4),
  ('pan-commode', 'sanitary', 'বাথরুমের প্যান ও কমোড', 'Bathroom Pan & Commode', null, 'পিস', 'piece', false, 1),
  ('water-line-fittings', 'sanitary', 'ওয়াটার লাইনের যাবতীয় সরঞ্জাম', 'Water Line Fittings', null, 'পিস', 'piece', false, 2),
  ('pipe-sanitary', 'sanitary', 'পাইপ লাইন ও স্যানিটারি সামগ্রী', 'Pipes & Sanitary Goods', null, 'পিস', 'piece', false, 3),
  ('water-tank', 'sanitary', 'জলের ট্যাঙ্ক', 'Water Tank', null, 'পিস', 'piece', true, 4),
  ('potato-tools', 'farming', 'আলু চাষের সমস্ত যন্ত্রপাতি', 'Potato Farming Tools', null, 'সেট', 'set', true, 1);

insert into public.feature_flags (key, enabled) values
  ('home.banners', true), ('home.categories', true), ('home.featured', true), ('home.notices', true),
  ('home.status', true), ('home.contact', true), ('home.customBlock', false),
  ('catalogue', true), ('catalogue.search', true), ('catalogue.filters', true),
  ('product.enquiry', true), ('contact.call', true), ('contact.whatsapp', true), ('enquiry', true),
  ('storeInfo', true), ('noticesInbox', true), ('push', true),
  ('settings', true), ('settings.theme', true), ('settings.language', true),
  ('appUpdate', true), ('deepLinks', true), ('analytics', true), ('template', false);

insert into public.home_sections (id, type, sort_order, options) values
  ('s-banners', 'banner_carousel', 1, '{}'),
  ('s-status', 'store_status', 2, '{}'),
  ('s-notices', 'notice_strip', 3, '{}'),
  ('s-categories', 'category_grid', 4, '{}'),
  ('s-featured', 'featured_products', 5, '{"maxItems":"8"}'),
  ('s-contact', 'quick_contact', 6, '{}');
