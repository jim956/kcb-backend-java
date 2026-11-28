package cn.kcb.common.api;

public record Friend(long otherId, boolean accepted, boolean incoming) {
}