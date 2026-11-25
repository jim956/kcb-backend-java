CREATE TABLE account (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    login VARCHAR(64) NOT NULL UNIQUE,
    display_name VARCHAR(80) NOT NULL,
    password_hash VARCHAR(100) NOT NULL
);
CREATE TABLE login_session (
    id CHAR(36) PRIMARY KEY,
    owner BIGINT NOT NULL,
    refresh_hash CHAR(64) NOT NULL UNIQUE,
    expires_at TIMESTAMP NOT NULL,
    FOREIGN KEY (owner) REFERENCES account(id)
);
CREATE TABLE login_audit (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    login VARCHAR(64) NOT NULL,
    source VARCHAR(64) NOT NULL,
    result VARCHAR(24) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE upload_policy (
    purpose VARCHAR(24) PRIMARY KEY,
    max_bytes BIGINT NOT NULL CHECK(max_bytes BETWEEN 1 AND 67108864),
    extensions VARCHAR(120) NOT NULL,
    version BIGINT NOT NULL DEFAULT 1
);
INSERT INTO upload_policy(purpose,max_bytes,extensions) VALUES
 ('image',5242880,'png,jpg,jpeg'), ('excel',10485760,'xlsx'),
 ('csv',5242880,'csv'), ('knowledge',16777216,'pdf,txt');
CREATE TABLE private_file (
    id CHAR(36) PRIMARY KEY,
    owner BIGINT NOT NULL,
    purpose VARCHAR(24) NOT NULL,
    name VARCHAR(255) NOT NULL,
    bytes BIGINT NOT NULL,
    media_type VARCHAR(128) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX(owner,created_at),
    FOREIGN KEY (owner) REFERENCES account(id),
    FOREIGN KEY (purpose) REFERENCES upload_policy(purpose)
);
