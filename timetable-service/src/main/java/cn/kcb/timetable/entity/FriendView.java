package cn.kcb.timetable.entity;

import lombok.Data;

@Data
public class FriendView {
    private Long otherId;
    private Boolean accepted;
    private Boolean incoming;
}