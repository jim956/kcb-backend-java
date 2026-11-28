package cn.kcb.timetable.entity;

import lombok.Data;

@Data
public class FriendshipEntity {
    private Long lowId;
    private Long highId;
    private Long requester;
    private Boolean accepted;
}