package cn.kcb.common.api;

import java.util.List;

public record KnowledgeFind(String query, List<String> documents, boolean hyde, boolean graph) {
}