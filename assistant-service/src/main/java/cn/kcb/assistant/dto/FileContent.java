package cn.kcb.assistant.dto;

public record FileContent(byte[] bytes, String type, String name) {
}