package cn.kcb.timetable.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("friendship")
public class FriendshipEntity {
    private Long lowId;
    private Long highId;
    private Long requester;
    private Boolean accepted;
}