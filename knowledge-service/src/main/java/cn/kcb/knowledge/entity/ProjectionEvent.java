package cn.kcb.knowledge.entity;

public record ProjectionEvent(String id, String domain, String doc, long version, boolean deleted) {
}