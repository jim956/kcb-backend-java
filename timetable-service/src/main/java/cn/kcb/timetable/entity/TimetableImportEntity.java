package cn.kcb.timetable.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("timetable_import")
public class TimetableImportEntity {
    @TableId(type = IdType.INPUT)
    private String id;
    private Long owner;
    private Long termId;
    private String fileId;
    private String format;
    private byte[] payload;
    private String state;
    private String draft;
    private Long version;
    private Long baseVersion;
    private String error;
    private String confirmKey;
    private Integer inserted;
    private LocalDateTime dispatched;
}