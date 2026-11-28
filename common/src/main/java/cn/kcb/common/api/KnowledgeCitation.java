package cn.kcb.common.api;

public record KnowledgeCitation(String doc, long version, int page, int position, String text,
                                String reason, double score) {
}