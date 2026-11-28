package cn.kcb.common.api;

public record AuthUser(long id, String login, String displayName, boolean administrator) {
}