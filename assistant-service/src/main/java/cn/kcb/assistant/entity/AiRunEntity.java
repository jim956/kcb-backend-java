package cn.kcb.assistant.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("ai_run")
public class AiRunEntity {
    @TableId(type = IdType.INPUT)
    private String id;
    private String branch;
    private Long owner;
    private String state;
    private String selected;
    private String question;
    private String answer;
    private String error;
    private LocalDateTime created;
    private LocalDateTime updated;
}