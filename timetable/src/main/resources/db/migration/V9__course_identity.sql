CREATE TABLE course (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    term_id BIGINT NOT NULL,
    name VARCHAR(120) NOT NULL,
    teacher VARCHAR(120) NOT NULL,
    INDEX(term_id,name,teacher),
    UNIQUE(term_id,id),
    FOREIGN KEY(term_id) REFERENCES term(id) ON DELETE CASCADE
);
INSERT INTO course(term_id,name,teacher)
SELECT DISTINCT term_id,course,teacher FROM course_rule;
ALTER TABLE course_rule ADD course_id BIGINT;
UPDATE course_rule r JOIN course c ON c.term_id=r.term_id AND c.name=r.course AND c.teacher=r.teacher
SET r.course_id=c.id;
ALTER TABLE course_rule MODIFY course_id BIGINT NOT NULL,
ADD FOREIGN KEY(term_id,course_id) REFERENCES course(term_id,id) ON DELETE CASCADE,
DROP COLUMN course, DROP COLUMN teacher;
