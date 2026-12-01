ALTER TABLE external_identities
    ADD COLUMN slug VARCHAR(160) NULL,
    ADD COLUMN category_slug VARCHAR(160) NULL;
