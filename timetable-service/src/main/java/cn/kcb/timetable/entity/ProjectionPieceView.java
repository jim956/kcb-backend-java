package cn.kcb.timetable.entity;

import lombok.Data;

@Data
public class ProjectionPieceView {
    private Integer position;
    private Integer page;
    private String text;
    private String course;
    private String teacher;
    private String location;
}