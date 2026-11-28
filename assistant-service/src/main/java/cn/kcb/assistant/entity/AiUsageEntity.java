package cn.kcb.assistant.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDate;
import lombok.Data;

@Data
@TableName("ai_usage")
public class AiUsageEntity {
    private Long owner;
    private LocalDate day;
    private Integer runs;
}