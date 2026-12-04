CREATE EXTENSION IF NOT EXISTS pg_trgm;

CREATE INDEX IF NOT EXISTS idx_catalog_fts
    ON catalog_items
    USING GIN (to_tsvector('english', coalesce(name, '') || ' ' || coalesce(description, '')));

CREATE INDEX IF NOT EXISTS idx_catalog_name_trgm
    ON catalog_items
    USING GIN (lower(name) gin_trgm_ops);
