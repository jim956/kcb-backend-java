package cn.kcb.assistant.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("ai_branch")
public class AiBranchEntity {
    @TableId(type = IdType.INPUT)
    private String id;
    private String room;
    private String head;
    private String running;
}