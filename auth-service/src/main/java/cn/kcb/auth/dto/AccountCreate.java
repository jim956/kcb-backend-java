package cn.kcb.auth.dto;

public record AccountCreate(String login, String displayName, String password,
                            boolean administrator) {
}