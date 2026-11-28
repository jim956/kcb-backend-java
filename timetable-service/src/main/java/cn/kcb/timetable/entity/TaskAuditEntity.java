package cn.kcb.timetable.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("task_audit")
public class TaskAuditEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long operatorId;
    private String taskId;
    private String oldState;
    private String newState;
    private LocalDateTime createdAt;
}