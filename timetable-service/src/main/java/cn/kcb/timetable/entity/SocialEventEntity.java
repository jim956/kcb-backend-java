package cn.kcb.timetable.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("social_event")
public class SocialEventEntity {
    @TableId(type = IdType.INPUT)
    private String id;
    private Long recipient;
    private String kind;
    private String source;
    private Boolean delivered;
    private LocalDateTime createdAt;
}