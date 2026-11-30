package cn.kcb.auth.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("login_guard_config")
public class LoginGuardConfigEntity {
    @TableId(type = IdType.INPUT)
    private Integer id;
    private Integer maxFailures;
    private Integer windowSeconds;
    private Long version;
    private Long updatedBy;
    private LocalDateTime updatedAt;
}