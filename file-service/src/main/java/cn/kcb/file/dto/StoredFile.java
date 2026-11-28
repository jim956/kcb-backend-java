package cn.kcb.file.dto;

public record StoredFile(String id, String purpose, String name, long bytes, String mediaType) {
}