-- EVQORA Supabase schema migration
-- Apply in the EXISTING project's SQL Editor. Never put service_role keys in client apps.

create extension if not exists pgcrypto;

create table if not exists public.categories (
  id uuid primary key default gen_random_uuid(),
  name text not null unique,
  slug text not null unique,
  description text,
  image_url text,
  is_active boolean not null default true,
  sort_order int not null default 0,
  created_at timestamptz not null default now()
);

create table if not exists public.products (
  id uuid primary key default gen_random_uuid(),
  category_id uuid references public.categories(id) on delete set null,
  name text not null,
  slug text not null unique,
  description text,
  price numeric(12,2) not null check (price >= 0),
  compare_at_price numeric(12,2) check (compare_at_price is null or compare_at_price >= price),
  images text[] not null default '{}',
  sizes text[] not null default '{}',
  colors text[] not null default '{}',
  is_active boolean not null default true,
  is_featured boolean not null default false,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table if not exists public.user_profiles (
  user_id uuid primary key references auth.users(id) on delete cascade,
  full_name text,
  phone text,
  role text not null default 'customer' check (role in ('customer','admin')),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table if not exists public.customers (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null unique references auth.users(id) on delete cascade,
  full_name text not null default '',
  phone text,
  email text,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table if not exists public.inventory (
  product_id uuid primary key references public.products(id) on delete cascade,
  quantity int not null default 0 check (quantity >= 0),
  reserved_quantity int not null default 0 check (reserved_quantity >= 0 and reserved_quantity <= quantity),
  updated_at timestamptz not null default now()
);

create table if not exists public.orders (
  id uuid primary key default gen_random_uuid(),
  order_number text not null unique default ('EVQ-' || upper(substr(replace(gen_random_uuid()::text,'-',''),1,10))),
  customer_id uuid not null references public.customers(id),
  user_id uuid not null references auth.users(id),
  status text not null default 'placed' check (status in ('placed','confirmed','packed','shipped','delivered','cancelled')),
  payment_method text not null default 'cod' check (payment_method = 'cod'),
  payment_status text not null default 'pending' check (payment_status in ('pending','collected','refunded')),
  subtotal numeric(12,2) not null check (subtotal >= 0),
  shipping_fee numeric(12,2) not null default 0 check (shipping_fee >= 0),
  total numeric(12,2) not null check (total >= 0),
  shipping_name text not null,
  shipping_phone text not null,
  shipping_address text not null,
  shipping_city text not null,
  shipping_postal_code text not null,
  customer_note text,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table if not exists public.order_items (
  id uuid primary key default gen_random_uuid(),
  order_id uuid not null references public.orders(id) on delete cascade,
  product_id uuid references public.products(id) on delete set null,
  product_name text not null,
  unit_price numeric(12,2) not null check (unit_price >= 0),
  quantity int not null check (quantity > 0),
  selected_size text,
  selected_color text,
  line_total numeric(12,2) not null check (line_total >= 0),
  created_at timestamptz not null default now()
);

create index if not exists products_category_active_idx on public.products(category_id,is_active);
create index if not exists orders_user_created_idx on public.orders(user_id,created_at desc);
create index if not exists orders_status_created_idx on public.orders(status,created_at desc);
create index if not exists order_items_order_idx on public.order_items(order_id);

create or replace function public.is_evqora_admin()
returns boolean language sql stable security definer
set search_path = public
as $$
  select exists (
    select 1 from public.user_profiles
    where user_id = auth.uid() and role = 'admin'
  );
$$;

create or replace function public.handle_new_evqora_user()
returns trigger language plpgsql security definer
set search_path = public
as $$
begin
  insert into public.user_profiles(user_id,full_name)
  values (new.id, coalesce(new.raw_user_meta_data->>'full_name',''))
  on conflict (user_id) do nothing;
  insert into public.customers(user_id,full_name,email)
  values (new.id, coalesce(new.raw_user_meta_data->>'full_name',''), new.email)
  on conflict (user_id) do nothing;
  return new;
end;
$$;

drop trigger if exists on_evqora_auth_user_created on auth.users;
create trigger on_evqora_auth_user_created
after insert on auth.users
for each row execute procedure public.handle_new_evqora_user();

-- Place COD order atomically: prices come from the database, stock is locked,
-- and customers cannot submit arbitrary totals or change another user's order.
create or replace function public.place_cod_order(
  p_items jsonb,
  p_shipping_name text,
  p_shipping_phone text,
  p_shipping_address text,
  p_shipping_city text,
  p_shipping_postal_code text,
  p_customer_note text default null
)
returns table(order_id uuid, order_number text, order_total numeric)
language plpgsql
security definer
set search_path = public
as $$
declare
  v_user uuid := auth.uid();
  v_customer uuid;
  v_order uuid := gen_random_uuid();
  v_number text := 'EVQ-' || upper(substr(replace(gen_random_uuid()::text,'-',''),1,10));
  v_item jsonb;
  v_product public.products%rowtype;
  v_qty int;
  v_size text;
  v_color text;
  v_subtotal numeric(12,2) := 0;
  v_line numeric(12,2);
begin
  if v_user is null then raise exception 'Sign in required'; end if;
  if jsonb_typeof(p_items) <> 'array' or jsonb_array_length(p_items) = 0 then
    raise exception 'Cart is empty';
  end if;
  if coalesce(trim(p_shipping_name),'') = '' or coalesce(trim(p_shipping_phone),'') = ''
     or coalesce(trim(p_shipping_address),'') = '' or coalesce(trim(p_shipping_city),'') = ''
     or coalesce(trim(p_shipping_postal_code),'') = '' then
    raise exception 'Complete delivery details are required';
  end if;

  select id into v_customer from public.customers where user_id = v_user;
  if v_customer is null then
    insert into public.customers(user_id,full_name,phone)
    values(v_user,trim(p_shipping_name),trim(p_shipping_phone))
    returning id into v_customer;
  end if;

  for v_item in select value from jsonb_array_elements(p_items)
  loop
    v_qty := (v_item->>'quantity')::int;
    if v_qty < 1 or v_qty > 20 then raise exception 'Invalid item quantity'; end if;
    select * into v_product from public.products
      where id = (v_item->>'product_id')::uuid and is_active = true for update;
    if not found then raise exception 'A product is unavailable'; end if;
    if not exists(select 1 from public.inventory where product_id=v_product.id and quantity-reserved_quantity >= v_qty for update) then
      raise exception 'Insufficient stock for %', v_product.name;
    end if;
    if (v_item ? 'size') and coalesce(v_item->>'size','') <> '' and not (v_item->>'size' = any(v_product.sizes)) then
      raise exception 'Invalid size for %', v_product.name;
    end if;
    if (v_item ? 'color') and coalesce(v_item->>'color','') <> '' and not (v_item->>'color' = any(v_product.colors)) then
      raise exception 'Invalid color for %', v_product.name;
    end if;
    v_line := v_product.price * v_qty;
    v_subtotal := v_subtotal + v_line;
  end loop;

  insert into public.orders(id,order_number,customer_id,user_id,subtotal,total,
    shipping_name,shipping_phone,shipping_address,shipping_city,shipping_postal_code,customer_note)
  values(v_order,v_number,v_customer,v_user,v_subtotal,v_subtotal,
    trim(p_shipping_name),trim(p_shipping_phone),trim(p_shipping_address),
    trim(p_shipping_city),trim(p_shipping_postal_code),p_customer_note);

  for v_item in select value from jsonb_array_elements(p_items)
  loop
    v_qty := (v_item->>'quantity')::int;
    v_size := nullif(v_item->>'size','');
    v_color := nullif(v_item->>'color','');
    select * into v_product from public.products where id=(v_item->>'product_id')::uuid;
    v_line := v_product.price * v_qty;
    insert into public.order_items(order_id,product_id,product_name,unit_price,quantity,selected_size,selected_color,line_total)
    values(v_order,v_product.id,v_product.name,v_product.price,v_qty,v_size,v_color,v_line);
    update public.inventory set quantity=quantity-v_qty, updated_at=now()
      where product_id=v_product.id;
  end loop;

  return query select v_order,v_number,v_subtotal;
end;
$$;

alter table public.categories enable row level security;
alter table public.products enable row level security;
alter table public.user_profiles enable row level security;
alter table public.customers enable row level security;
alter table public.inventory enable row level security;
alter table public.orders enable row level security;
alter table public.order_items enable row level security;

drop policy if exists "Active categories are public" on public.categories;
create policy "Active categories are public" on public.categories for select using (is_active or public.is_evqora_admin());
drop policy if exists "Admins manage categories" on public.categories;
create policy "Admins manage categories" on public.categories for all using (public.is_evqora_admin()) with check (public.is_evqora_admin());

drop policy if exists "Active products are public" on public.products;
create policy "Active products are public" on public.products for select using (is_active or public.is_evqora_admin());
drop policy if exists "Admins manage products" on public.products;
create policy "Admins manage products" on public.products for all using (public.is_evqora_admin()) with check (public.is_evqora_admin());

drop policy if exists "Users read own profile" on public.user_profiles;
create policy "Users read own profile" on public.user_profiles for select using (user_id=auth.uid() or public.is_evqora_admin());
drop policy if exists "Users update own profile" on public.user_profiles;
create policy "Users update own profile" on public.user_profiles for update using (user_id=auth.uid()) with check (user_id=auth.uid() and role='customer');
drop policy if exists "Admins manage profiles" on public.user_profiles;
create policy "Admins manage profiles" on public.user_profiles for all using (public.is_evqora_admin()) with check (public.is_evqora_admin());

drop policy if exists "Customers read own record" on public.customers;
create policy "Customers read own record" on public.customers for select using (user_id=auth.uid() or public.is_evqora_admin());
drop policy if exists "Customers update own record" on public.customers;
create policy "Customers update own record" on public.customers for update using (user_id=auth.uid()) with check (user_id=auth.uid());
drop policy if exists "Admins manage customers" on public.customers;
create policy "Admins manage customers" on public.customers for all using (public.is_evqora_admin()) with check (public.is_evqora_admin());

drop policy if exists "Inventory public availability only" on public.inventory;
create policy "Inventory public availability only" on public.inventory for select using (true);
drop policy if exists "Admins manage inventory" on public.inventory;
create policy "Admins manage inventory" on public.inventory for all using (public.is_evqora_admin()) with check (public.is_evqora_admin());

drop policy if exists "Customers read own orders" on public.orders;
create policy "Customers read own orders" on public.orders for select using (user_id=auth.uid() or public.is_evqora_admin());
drop policy if exists "Admins update orders" on public.orders;
create policy "Admins update orders" on public.orders for update using (public.is_evqora_admin()) with check (public.is_evqora_admin());

drop policy if exists "Customers read own order items" on public.order_items;
create policy "Customers read own order items" on public.order_items for select
using (exists(select 1 from public.orders o where o.id=order_id and (o.user_id=auth.uid() or public.is_evqora_admin())));
drop policy if exists "Admins manage order items" on public.order_items;
create policy "Admins manage order items" on public.order_items for all using (public.is_evqora_admin()) with check (public.is_evqora_admin());

revoke all on function public.place_cod_order(jsonb,text,text,text,text,text,text) from public;
grant execute on function public.place_cod_order(jsonb,text,text,text,text,text,text) to authenticated;
grant execute on function public.is_evqora_admin() to authenticated;

-- Enable realtime for shared admin/customer order views.
do $$
begin
  if not exists (select 1 from pg_publication_tables where pubname='supabase_realtime' and schemaname='public' and tablename='orders') then
    alter publication supabase_realtime add table public.orders;
  end if;
  if not exists (select 1 from pg_publication_tables where pubname='supabase_realtime' and schemaname='public' and tablename='order_items') then
    alter publication supabase_realtime add table public.order_items;
  end if;
  if not exists (select 1 from pg_publication_tables where pubname='supabase_realtime' and schemaname='public' and tablename='inventory') then
    alter publication supabase_realtime add table public.inventory;
  end if;
end $$;

-- After creating your trusted admin account, promote it from SQL Editor:
-- update public.user_profiles set role='admin' where user_id=(select id from auth.users where email='YOUR_ADMIN_EMAIL');
