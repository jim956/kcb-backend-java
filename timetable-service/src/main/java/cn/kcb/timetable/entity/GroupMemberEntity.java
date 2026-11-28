package cn.kcb.timetable.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("group_member")
public class GroupMemberEntity {
    private Long groupId;
    private Long member;
    private Boolean accepted;
}