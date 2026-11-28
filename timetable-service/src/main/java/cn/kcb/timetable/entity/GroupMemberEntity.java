package cn.kcb.timetable.entity;

import lombok.Data;

@Data
public class GroupMemberEntity {
    private Long groupId;
    private Long member;
    private Boolean accepted;
}