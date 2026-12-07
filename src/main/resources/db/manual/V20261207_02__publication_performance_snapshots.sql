CREATE TABLE publication_performance_snapshots (
    id BIGINT NOT NULL AUTO_INCREMENT,
    publication_id BIGINT NOT NULL,
    observed_at DATETIME(6) NOT NULL,
    views BIGINT NOT NULL,
    reactions BIGINT NOT NULL,
    forwards BIGINT NOT NULL,
    comments BIGINT NOT NULL,
    source VARCHAR(40) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_publication_performance_observation
        UNIQUE (publication_id, observed_at, source),
    CONSTRAINT fk_publication_performance_publication
        FOREIGN KEY (publication_id) REFERENCES publications (id)
);

CREATE INDEX idx_publication_performance_observed_at
    ON publication_performance_snapshots (observed_at);
