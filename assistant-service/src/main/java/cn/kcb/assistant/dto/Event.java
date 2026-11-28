package cn.kcb.assistant.dto;

public record Event(long seq, String type, String body, String time) {
}