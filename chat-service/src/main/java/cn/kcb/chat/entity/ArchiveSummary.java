package cn.kcb.chat.entity;

import com.fasterxml.jackson.annotation.JsonProperty;

public record ArchiveSummary(@JsonProperty("_id") String id, String state,
                             String fileId, String indexState) {
}