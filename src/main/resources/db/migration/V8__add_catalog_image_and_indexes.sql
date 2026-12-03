ALTER TABLE catalog_items ADD COLUMN IF NOT EXISTS image_url VARCHAR(500);

CREATE INDEX IF NOT EXISTS idx_catalog_category ON catalog_items(category_id);
CREATE INDEX IF NOT EXISTS idx_catalog_status   ON catalog_items(status);
CREATE INDEX IF NOT EXISTS idx_catalog_name     ON catalog_items(name);