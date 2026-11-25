CREATE TABLE term (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, owner BIGINT NOT NULL, name VARCHAR(80) NOT NULL,
 monday DATE NOT NULL, weeks INT NOT NULL, zone VARCHAR(64) NOT NULL, version BIGINT NOT NULL DEFAULT 1,
 UNIQUE(owner,monday)
);
CREATE TABLE slot (
 term_id BIGINT NOT NULL, number INT NOT NULL, start_time TIME NOT NULL, end_time TIME NOT NULL,
 PRIMARY KEY(term_id,number), FOREIGN KEY(term_id) REFERENCES term(id) ON DELETE CASCADE
);
CREATE TABLE course_rule (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, term_id BIGINT NOT NULL, course VARCHAR(120) NOT NULL,
 weekday INT NOT NULL, first_slot INT NOT NULL, last_slot INT NOT NULL, weeks VARCHAR(255) NOT NULL,
 location VARCHAR(120) NOT NULL, FOREIGN KEY(term_id) REFERENCES term(id) ON DELETE CASCADE
);
CREATE TABLE schedule_exception (
 rule_id BIGINT NOT NULL, original_date DATE NOT NULL, target_date DATE,
 first_slot INT, last_slot INT, PRIMARY KEY(rule_id,original_date),
 FOREIGN KEY(rule_id) REFERENCES course_rule(id) ON DELETE CASCADE
);
