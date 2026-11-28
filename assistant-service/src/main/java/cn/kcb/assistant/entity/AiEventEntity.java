package cn.kcb.assistant.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("ai_event")
public class AiEventEntity {
    private String runId;
    private Long seq;
    private String type;
    private String body;
    private LocalDateTime created;
}