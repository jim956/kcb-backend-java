package cn.kcb.knowledge.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("knowledge_doc")
public class KnowledgeDocEntity {
    @TableId(type = IdType.INPUT)
    private String id;
    private Long owner;
    private String fileId;
    private String name;
    private Long version;
    private String state;
    private byte[] payload;
    private String mediaType;
    private LocalDateTime claimed;
    private String error;
}