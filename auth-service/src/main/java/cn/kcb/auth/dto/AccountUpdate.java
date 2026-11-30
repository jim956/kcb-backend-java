package cn.kcb.auth.dto;

public record AccountUpdate(String displayName, Boolean administrator, Boolean disabled) {
}