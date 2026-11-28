package cn.kcb.timetable.entity;

import lombok.Data;

@Data
public class TimetableGrantEntity {
    private Long owner;
    private String audience;
    private Long target;
    private String detail;
}