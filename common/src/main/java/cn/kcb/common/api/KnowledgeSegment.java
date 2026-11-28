package cn.kcb.common.api;

public record KnowledgeSegment(String doc, long version, int page, int position, String text, String vector) {
}