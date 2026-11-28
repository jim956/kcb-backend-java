package cn.kcb.timetable.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("knowledge_event_outbox")
public class KnowledgeEventOutboxEntity {
    @TableId(type = IdType.INPUT)
    private String id;
    private String doc;
    private Long version;
    private Boolean deleted;
    private Boolean published;
    private LocalDateTime createdAt;
}