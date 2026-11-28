package cn.kcb.file.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("private_file")
public class PrivateFile {
    @TableId(type = IdType.INPUT)
    private String id;
    private Long owner;
    private String purpose;
    private String name;
    private Long bytes;
    private String mediaType;
    private LocalDateTime createdAt;
}