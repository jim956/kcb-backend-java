package cn.kcb.assistant.entity;

import java.time.LocalDate;
import lombok.Data;

@Data
public class AiUsageEntity {
    private Long owner;
    private LocalDate day;
    private Integer runs;
}