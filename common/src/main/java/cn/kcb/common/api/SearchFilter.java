package cn.kcb.common.api;

public record SearchFilter(String query, String sender, String from, String to,
                           String conversation, String archive) {
}