create table check_results (
    id uuid not null,
    created_at timestamp(6) with time zone not null,
    updated_at timestamp(6) with time zone not null,
    source varchar(16) not null,
    verdict varchar(32) not null,
    site_code varchar(64),
    product_id uuid,
    currency varchar(3),
    needs_review boolean not null,
    image_sha256 varchar(64),
    checked_at timestamp(6) with time zone not null,
    claim jsonb,
    analysis jsonb,
    rules jsonb,
    extraction jsonb,
    constraint check_results_pkey primary key (id)
);

create index idx_check_results_checked_at on check_results (checked_at desc);
create index idx_check_results_product_id on check_results (product_id);
create index idx_check_results_verdict on check_results (verdict);
