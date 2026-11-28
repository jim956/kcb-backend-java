package cn.kcb.knowledge.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("knowledge_chunk")
public class KnowledgeChunkEntity {
    private String doc;
    private Long version;
    private Integer position;
    private Integer page;
    private String text;
    private String vector;
}