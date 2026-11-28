package cn.kcb.auth.dto;

public record ProfileResponse(long id, String login, String displayName, boolean administrator) {
}