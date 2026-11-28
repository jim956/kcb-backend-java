package cn.kcb.auth.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("login_session")
public class LoginSession {
    @TableId(type = IdType.INPUT)
    private String id;
    private Long owner;
    private String refreshHash;
    private LocalDateTime expiresAt;
}