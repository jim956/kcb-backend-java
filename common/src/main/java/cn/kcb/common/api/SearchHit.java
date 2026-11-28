package cn.kcb.common.api;

public record SearchHit(String source, String scope, long seq, String sender, String time, String text) {
}