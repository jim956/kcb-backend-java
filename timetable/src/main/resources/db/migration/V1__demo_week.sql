CREATE TABLE demo_lesson (
    id VARCHAR(40) PRIMARY KEY,
    name VARCHAR(80) NOT NULL,
    location VARCHAR(80) NOT NULL,
    period INT NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL
);
INSERT INTO demo_lesson VALUES
    ('math-1','高等数学','教学楼 A101',1,'08:00','08:45'),
    ('english-3','大学英语','教学楼 B203',3,'10:00','10:45');
