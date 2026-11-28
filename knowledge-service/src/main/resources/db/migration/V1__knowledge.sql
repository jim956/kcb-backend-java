CREATE TABLE IF NOT EXISTS knowledge_doc (
    id CHAR(36) PRIMARY KEY,
    owner BIGINT NOT NULL,
    file_id CHAR(36) NOT NULL,
    name VARCHAR(255) NOT NULL,
    version BIGINT NOT NULL,
    state VARCHAR(16) NOT NULL,
    payload LONGBLOB,
    media_type VARCHAR(100) NOT NULL,
    claimed TIMESTAMP NULL,
    error VARCHAR(300),
    INDEX (owner)
);

CREATE TABLE IF NOT EXISTS knowledge_chunk (
    doc CHAR(36) NOT NULL,
    version BIGINT NOT NULL,
    position INT NOT NULL,
    page INT NOT NULL,
    text MEDIUMTEXT NOT NULL,
    vector JSON,
    PRIMARY KEY (doc, version, position),
    FOREIGN KEY (doc) REFERENCES knowledge_doc(id)
);

CREATE TABLE IF NOT EXISTS knowledge_event (
    id CHAR(36) PRIMARY KEY,
    doc CHAR(36) NOT NULL,
    version BIGINT NOT NULL,
    deleted BOOLEAN NOT NULL,
    sent BOOLEAN NOT NULL DEFAULT FALSE,
    domain VARCHAR(12) NOT NULL DEFAULT 'document',
    INDEX (sent)
);

CREATE TABLE IF NOT EXISTS projection_checkpoint (
    domain VARCHAR(12) NOT NULL,
    source_id VARCHAR(64) NOT NULL,
    version BIGINT NOT NULL,
    deleted BOOLEAN NOT NULL,
    event_id CHAR(36) NOT NULL,
    PRIMARY KEY (domain, source_id)
);