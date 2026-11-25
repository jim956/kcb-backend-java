CREATE TABLE timetable_import (
 id CHAR(36) PRIMARY KEY, owner BIGINT NOT NULL, term_id BIGINT NOT NULL, file_id CHAR(36) NOT NULL,
 format VARCHAR(12) NOT NULL, payload LONGBLOB, state VARCHAR(16) NOT NULL DEFAULT 'queued',
 draft JSON, version BIGINT NOT NULL DEFAULT 1, base_version BIGINT NOT NULL,
 error VARCHAR(500), confirm_key VARCHAR(80), inserted INT DEFAULT 0,
 dispatched TIMESTAMP NULL, FOREIGN KEY(term_id) REFERENCES term(id), INDEX(state,dispatched)
);
