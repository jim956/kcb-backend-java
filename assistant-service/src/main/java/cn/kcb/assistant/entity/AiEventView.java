package cn.kcb.assistant.entity;

import lombok.Data;

@Data
public class AiEventView {
    private Long seq;
    private String type;
    private String body;
    private String time;
}