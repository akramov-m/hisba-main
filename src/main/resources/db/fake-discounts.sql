create unique index if not exists uk_fake_discounts_open_product on fake_discounts (product_id) where status = 'NEW';
