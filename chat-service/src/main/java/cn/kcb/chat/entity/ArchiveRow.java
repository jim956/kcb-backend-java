package cn.kcb.chat.entity;

public record ArchiveRow(long line, String sender, String time, String text,
                         String mapped, String instant, String error) {
}