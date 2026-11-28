package cn.kcb.assistant.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("ai_message")
public class AiMessageEntity {
    @TableId(type = IdType.INPUT)
    private String id;
    private String room;
    private String parent;
    private String role;
    private String content;
    private String attachment;
    private String checkpoint;
    private String sources;
}