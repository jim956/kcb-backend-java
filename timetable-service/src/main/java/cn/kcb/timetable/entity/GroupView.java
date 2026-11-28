package cn.kcb.timetable.entity;

import lombok.Data;

@Data
public class GroupView {
    private Long id;
    private String name;
    private Boolean accepted;
}