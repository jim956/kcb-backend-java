package cn.kcb.knowledge.service;

public interface KnowledgeEventService {
    void ingest(String id, String doc, long version, boolean deleted);
}