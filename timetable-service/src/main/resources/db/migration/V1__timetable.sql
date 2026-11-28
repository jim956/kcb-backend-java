CREATE TABLE IF NOT EXISTS term (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    owner BIGINT NOT NULL,
    name VARCHAR(80) NOT NULL,
    monday DATE NOT NULL,
    weeks INT NOT NULL,
    zone VARCHAR(64) NOT NULL,
    version BIGINT NOT NULL DEFAULT 1,
    UNIQUE (owner, monday)
);

CREATE TABLE IF NOT EXISTS slot (
    term_id BIGINT NOT NULL,
    number INT NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    PRIMARY KEY (term_id, number),
    FOREIGN KEY (term_id) REFERENCES term(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS course (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    term_id BIGINT NOT NULL,
    name VARCHAR(120) NOT NULL,
    teacher VARCHAR(120) NOT NULL,
    INDEX (term_id, name, teacher),
    UNIQUE (term_id, id),
    FOREIGN KEY (term_id) REFERENCES term(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS course_rule (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    term_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    weekday INT NOT NULL,
    first_slot INT NOT NULL,
    last_slot INT NOT NULL,
    weeks VARCHAR(255) NOT NULL,
    location VARCHAR(120) NOT NULL,
    FOREIGN KEY (term_id, course_id) REFERENCES course(term_id, id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS schedule_exception (
    rule_id BIGINT NOT NULL,
    original_date DATE NOT NULL,
    target_date DATE,
    first_slot INT,
    last_slot INT,
    PRIMARY KEY (rule_id, original_date),
    FOREIGN KEY (rule_id) REFERENCES course_rule(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS timetable_import (
    id CHAR(36) PRIMARY KEY,
    owner BIGINT NOT NULL,
    term_id BIGINT NOT NULL,
    file_id CHAR(36) NOT NULL,
    format VARCHAR(12) NOT NULL,
    payload LONGBLOB,
    state VARCHAR(16) NOT NULL DEFAULT 'queued',
    draft JSON,
    version BIGINT NOT NULL DEFAULT 1,
    base_version BIGINT NOT NULL,
    error VARCHAR(500),
    confirm_key VARCHAR(80),
    inserted INT DEFAULT 0,
    dispatched TIMESTAMP NULL,
    FOREIGN KEY (term_id) REFERENCES term(id),
    INDEX (state, dispatched)
);

CREATE TABLE IF NOT EXISTS task_audit (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    operator_id BIGINT NOT NULL,
    task_id CHAR(36) NOT NULL,
    old_state VARCHAR(16) NOT NULL,
    new_state VARCHAR(16) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS friendship (
    low_id BIGINT NOT NULL,
    high_id BIGINT NOT NULL,
    requester BIGINT NOT NULL,
    accepted BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY (low_id, high_id)
);

CREATE TABLE IF NOT EXISTS study_group (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(80) NOT NULL
);

CREATE TABLE IF NOT EXISTS group_member (
    group_id BIGINT NOT NULL,
    member BIGINT NOT NULL,
    accepted BOOLEAN NOT NULL,
    PRIMARY KEY (group_id, member),
    INDEX (member, accepted),
    FOREIGN KEY (group_id) REFERENCES study_group(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS timetable_grant (
    owner BIGINT NOT NULL,
    audience VARCHAR(8) NOT NULL,
    target BIGINT NOT NULL,
    detail VARCHAR(8) NOT NULL,
    PRIMARY KEY (owner, audience, target)
);

CREATE TABLE IF NOT EXISTS empty_week (
    term_id BIGINT NOT NULL,
    monday DATE NOT NULL,
    PRIMARY KEY (term_id, monday),
    FOREIGN KEY (term_id) REFERENCES term(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS social_event (
    id CHAR(36) PRIMARY KEY,
    recipient BIGINT NOT NULL,
    kind VARCHAR(24) NOT NULL,
    source VARCHAR(80) NOT NULL,
    delivered BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX (delivered)
);

CREATE TABLE IF NOT EXISTS demo_lesson (
    id VARCHAR(40) PRIMARY KEY,
    name VARCHAR(80) NOT NULL,
    location VARCHAR(80) NOT NULL,
    period INT NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL
);

INSERT IGNORE INTO demo_lesson VALUES
    ('math-1', '高等数学', '教学楼 A101', 1, '08:00', '08:45'),
    ('english-3', '大学英语', '教学楼 B203', 3, '10:00', '10:45');