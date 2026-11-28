package cn.kcb.assistant.dto;

public record History(String id, String parent, String role, String content,
                      String attachment, boolean hasSources) {
}