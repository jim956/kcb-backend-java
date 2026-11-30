package cn.kcb.auth.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("account")
public class Account {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String login;
    private String displayName;
    private String passwordHash;
    private Boolean administrator;
    private Boolean disabled;
    private LocalDateTime createdAt;
}