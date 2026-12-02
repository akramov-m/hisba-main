create extension if not exists pg_trgm;

create table brands (
    id uuid not null,
    created_at timestamp(6) with time zone not null,
    updated_at timestamp(6) with time zone not null,
    image_url varchar(2048),
    name varchar(255) not null,
    normalized_name varchar(255) not null,
    constraint brands_pkey primary key (id),
    constraint uk_brands_normalized_name unique (normalized_name)
);

create table sites (
    id uuid not null,
    created_at timestamp(6) with time zone not null,
    updated_at timestamp(6) with time zone not null,
    code varchar(64) not null,
    logo_url varchar(2048),
    name varchar(255) not null,
    url varchar(2048),
    constraint sites_pkey primary key (id),
    constraint uk_sites_code unique (code)
);

create table products (
    id uuid not null,
    created_at timestamp(6) with time zone not null,
    updated_at timestamp(6) with time zone not null,
    attributes jsonb,
    category varchar(255),
    external_id varchar(128) not null,
    first_scraped_at timestamp(6) with time zone not null,
    image_url varchar(2048),
    last_scraped_at timestamp(6) with time zone,
    model varchar(255),
    name varchar(1024) not null,
    normalized_url varchar(2048),
    url varchar(2048),
    brand_id uuid,
    site_id uuid not null,
    constraint products_pkey primary key (id),
    constraint uk_products_site_external_id unique (site_id, external_id),
    constraint fk973blrsb97294fd9xkfhv7flj foreign key (site_id) references sites (id),
    constraint fka3a4mpsfdf4d2y6r8ra3sc8mv foreign key (brand_id) references brands (id)
);

create index idx_products_brand_id on products (brand_id);
create index idx_products_category on products (category);
create index idx_products_site_brand on products (site_id, brand_id);
create index idx_products_site_normalized_url on products (site_id, normalized_url);

create table products_price_history (
    id uuid not null,
    created_at timestamp(6) with time zone not null,
    updated_at timestamp(6) with time zone not null,
    amount numeric(19, 2) not null,
    availability varchar(32) not null,
    currency varchar(3) not null,
    discount_percent numeric(5, 2),
    old_amount numeric(19, 2),
    scraped_at timestamp(6) with time zone not null,
    product_id uuid not null,
    constraint products_price_history_pkey primary key (id),
    constraint uk_price_history_product_scraped_at unique (product_id, scraped_at),
    constraint ck_price_history_amount_positive check (amount > 0),
    constraint ck_price_history_discount_range
        check (discount_percent is null or (discount_percent >= 0 and discount_percent <= 100)),
    constraint ck_price_history_old_amount_positive check (old_amount is null or old_amount > 0),
    constraint products_price_history_availability_check
        check (availability in ('IN_STOCK', 'OUT_OF_STOCK', 'PRE_ORDER', 'UNKNOWN')),
    constraint fke131frnhqlebtw3q4i8m8nlsp foreign key (product_id) references products (id)
);
