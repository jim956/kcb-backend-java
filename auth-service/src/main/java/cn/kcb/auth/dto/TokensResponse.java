package cn.kcb.auth.dto;

public record TokensResponse(String accessToken, String refreshToken) {
}