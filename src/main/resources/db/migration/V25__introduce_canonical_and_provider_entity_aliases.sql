ALTER TABLE external_identities
    ADD COLUMN external_url VARCHAR(500) NULL,
    ADD COLUMN first_seen_at TIMESTAMP(6) NULL,
    ADD COLUMN last_seen_at TIMESTAMP(6) NULL,
    ADD COLUMN mapping_status VARCHAR(20) NOT NULL DEFAULT 'VERIFIED',
    ADD COLUMN is_active BOOLEAN NOT NULL DEFAULT TRUE;

UPDATE external_identities
SET first_seen_at = created_at,
    last_seen_at = updated_at
WHERE first_seen_at IS NULL OR last_seen_at IS NULL;

CREATE TABLE entity_aliases (
    id BIGINT NOT NULL AUTO_INCREMENT,
    resource_type VARCHAR(30) NOT NULL,
    canonical_id BIGINT NOT NULL,
    alias_type VARCHAR(30) NOT NULL,
    alias VARCHAR(180) NOT NULL,
    normalized_alias VARCHAR(180) NOT NULL,
    language VARCHAR(12) NULL,
    is_preferred BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_entity_alias_canonical
        UNIQUE (resource_type, canonical_id, alias_type, normalized_alias),
    INDEX idx_entity_alias_lookup (resource_type, alias_type, normalized_alias),
    INDEX idx_entity_alias_canonical (resource_type, canonical_id)
) ENGINE=InnoDB;

CREATE TABLE provider_entity_aliases (
    id BIGINT NOT NULL AUTO_INCREMENT,
    external_identity_id BIGINT NOT NULL,
    alias_type VARCHAR(30) NOT NULL,
    alias_value VARCHAR(500) NOT NULL,
    normalized_value VARCHAR(500) NOT NULL,
    language VARCHAR(12) NULL,
    is_primary BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_provider_entity_alias_value
        UNIQUE (external_identity_id, alias_type, normalized_value),
    CONSTRAINT fk_provider_entity_alias_identity
        FOREIGN KEY (external_identity_id) REFERENCES external_identities (id) ON DELETE CASCADE,
    INDEX idx_provider_entity_alias_lookup (alias_type, normalized_value)
) ENGINE=InnoDB;

INSERT INTO provider_entity_aliases
    (external_identity_id, alias_type, alias_value, normalized_value, is_primary)
SELECT id, 'SLUG', slug, LOWER(TRIM(slug)), TRUE
FROM external_identities
WHERE slug IS NOT NULL AND TRIM(slug) <> '';

INSERT INTO provider_entity_aliases
    (external_identity_id, alias_type, alias_value, normalized_value, is_primary)
SELECT id, 'CATEGORY_SLUG', category_slug, LOWER(TRIM(category_slug)), TRUE
FROM external_identities
WHERE category_slug IS NOT NULL AND TRIM(category_slug) <> '';
