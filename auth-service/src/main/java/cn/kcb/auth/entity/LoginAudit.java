package cn.kcb.auth.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("login_audit")
public class LoginAudit {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String login;
    private String source;
    private String result;
    private LocalDateTime createdAt;
}