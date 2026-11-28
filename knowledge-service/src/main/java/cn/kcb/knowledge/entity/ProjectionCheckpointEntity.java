package cn.kcb.knowledge.entity;

import lombok.Data;

@Data
public class ProjectionCheckpointEntity {
    private String domain;
    private String sourceId;
    private Long version;
    private Boolean deleted;
    private String eventId;
}