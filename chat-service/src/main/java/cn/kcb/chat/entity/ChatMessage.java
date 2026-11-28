package cn.kcb.chat.entity;

public record ChatMessage(long seq, long sender, String text, String time, Long quote,
                          String summary, int readBy) {
}