package cn.kcb.knowledge.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("projection_checkpoint")
public class ProjectionCheckpointEntity {
    private String domain;
    private String sourceId;
    private Long version;
    private Boolean deleted;
    private String eventId;
}