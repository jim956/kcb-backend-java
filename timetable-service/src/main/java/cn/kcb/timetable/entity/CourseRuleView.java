package cn.kcb.timetable.entity;

import lombok.Data;

@Data
public class CourseRuleView {
    private Long id;
    private String course;
    private Integer weekday;
    private Integer firstSlot;
    private Integer lastSlot;
    private String weeks;
    private String location;
    private String teacher;
    private Long courseId;
}