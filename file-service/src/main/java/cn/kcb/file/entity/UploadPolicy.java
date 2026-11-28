package cn.kcb.file.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("upload_policy")
public class UploadPolicy {
    @TableId(type = IdType.INPUT)
    private String purpose;
    private Long maxBytes;
    private String extensions;
    private Long version;
}