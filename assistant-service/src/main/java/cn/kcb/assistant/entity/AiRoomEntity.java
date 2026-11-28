package cn.kcb.assistant.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("ai_room")
public class AiRoomEntity {
    @TableId(type = IdType.INPUT)
    private String id;
    private Long owner;
    private String title;
    private LocalDateTime created;
}