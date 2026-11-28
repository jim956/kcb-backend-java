package cn.kcb.knowledge.entity;

import lombok.Data;

@Data
public class KnowledgeChunkEntity {
    private String doc;
    private Long version;
    private Integer position;
    private Integer page;
    private String text;
    private String vector;
}