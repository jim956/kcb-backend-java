CREATE TABLE friendship (
 low_id BIGINT NOT NULL, high_id BIGINT NOT NULL, requester BIGINT NOT NULL, accepted BOOLEAN NOT NULL DEFAULT FALSE,
 PRIMARY KEY(low_id,high_id)
);
CREATE TABLE study_group (id BIGINT AUTO_INCREMENT PRIMARY KEY, name VARCHAR(80) NOT NULL);
CREATE TABLE group_member (
 group_id BIGINT NOT NULL, member BIGINT NOT NULL, accepted BOOLEAN NOT NULL,
 PRIMARY KEY(group_id,member), INDEX(member,accepted), FOREIGN KEY(group_id) REFERENCES study_group(id) ON DELETE CASCADE
);
CREATE TABLE timetable_grant (
 owner BIGINT NOT NULL, audience VARCHAR(8) NOT NULL, target BIGINT NOT NULL, detail VARCHAR(8) NOT NULL,
 PRIMARY KEY(owner,audience,target)
);
CREATE TABLE empty_week (
 term_id BIGINT NOT NULL, monday DATE NOT NULL, PRIMARY KEY(term_id,monday),
 FOREIGN KEY(term_id) REFERENCES term(id) ON DELETE CASCADE
);
