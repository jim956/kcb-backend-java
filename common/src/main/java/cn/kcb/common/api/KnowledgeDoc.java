package cn.kcb.common.api;

public record KnowledgeDoc(String id, String fileId, String name, long version, String state, String error) {
}