ALTER TABLE knowledge_event ADD domain VARCHAR(12) NOT NULL DEFAULT 'document';
CREATE TABLE projection_checkpoint(domain VARCHAR(12) NOT NULL,source_id VARCHAR(64) NOT NULL,version BIGINT NOT NULL,deleted BOOLEAN NOT NULL,
 event_id CHAR(36) NOT NULL,PRIMARY KEY(domain,source_id));
ALTER TABLE course_rule ADD teacher VARCHAR(120) NOT NULL DEFAULT '';
