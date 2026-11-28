package cn.kcb.chat.entity;

public record SendMessage(String clientId, String text, Long quote) {
}