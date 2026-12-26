ALTER TABLE products ADD COLUMN deleted_at TIMESTAMPTZ NULL;
CREATE INDEX idx_products_live ON products (seller_id, created_at DESC) WHERE deleted_at IS NULL;
