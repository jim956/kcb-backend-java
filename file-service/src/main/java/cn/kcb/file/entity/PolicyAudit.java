package cn.kcb.file.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("policy_audit")
public class PolicyAudit {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long operatorId;
    private String purpose;
    private String oldValue;
    private String newValue;
    private LocalDateTime createdAt;
}