CREATE TABLE IF NOT EXISTS ai_room (
    id CHAR(36) PRIMARY KEY,
    owner BIGINT NOT NULL,
    title VARCHAR(120) NOT NULL,
    created TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX (owner)
);

CREATE TABLE IF NOT EXISTS ai_branch (
    id CHAR(36) PRIMARY KEY,
    room CHAR(36) NOT NULL,
    head CHAR(36),
    running CHAR(36),
    FOREIGN KEY (room) REFERENCES ai_room(id)
);

CREATE TABLE IF NOT EXISTS ai_message (
    id CHAR(36) PRIMARY KEY,
    room CHAR(36) NOT NULL,
    parent CHAR(36),
    role VARCHAR(12) NOT NULL,
    content MEDIUMTEXT NOT NULL,
    attachment CHAR(36),
    checkpoint VARCHAR(100),
    sources JSON,
    FOREIGN KEY (room) REFERENCES ai_room(id)
);

CREATE TABLE IF NOT EXISTS ai_run (
    id CHAR(36) PRIMARY KEY,
    branch CHAR(36) NOT NULL,
    owner BIGINT NOT NULL,
    state VARCHAR(16) NOT NULL,
    selected JSON NOT NULL,
    question CHAR(36) NOT NULL,
    answer CHAR(36),
    error VARCHAR(300),
    created TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX (owner, created),
    FOREIGN KEY (branch) REFERENCES ai_branch(id)
);

CREATE TABLE IF NOT EXISTS ai_event (
    run_id CHAR(36) NOT NULL,
    seq BIGINT NOT NULL,
    type VARCHAR(20) NOT NULL,
    body JSON NOT NULL,
    created TIMESTAMP(3) DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (run_id, seq),
    FOREIGN KEY (run_id) REFERENCES ai_run(id)
);

CREATE TABLE IF NOT EXISTS ai_usage (
    owner BIGINT NOT NULL,
    day DATE NOT NULL,
    runs INT NOT NULL,
    PRIMARY KEY (owner, day)
);