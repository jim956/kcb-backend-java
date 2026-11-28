CREATE TABLE IF NOT EXISTS upload_policy (
    purpose VARCHAR(24) PRIMARY KEY,
    max_bytes BIGINT NOT NULL CHECK (max_bytes BETWEEN 1 AND 67108864),
    extensions VARCHAR(120) NOT NULL,
    version BIGINT NOT NULL DEFAULT 1
);

INSERT IGNORE INTO upload_policy(purpose, max_bytes, extensions) VALUES
    ('image', 5242880, 'png,jpg,jpeg'),
    ('excel', 10485760, 'xlsx'),
    ('csv', 5242880, 'csv'),
    ('knowledge', 16777216, 'pdf,txt');

CREATE TABLE IF NOT EXISTS private_file (
    id CHAR(36) PRIMARY KEY,
    owner BIGINT NOT NULL,
    purpose VARCHAR(24) NOT NULL,
    name VARCHAR(255) NOT NULL,
    bytes BIGINT NOT NULL,
    media_type VARCHAR(128) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX (owner, created_at)
);

CREATE TABLE IF NOT EXISTS policy_audit (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    operator_id BIGINT NOT NULL,
    purpose VARCHAR(24) NOT NULL,
    old_value JSON NOT NULL,
    new_value JSON NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);