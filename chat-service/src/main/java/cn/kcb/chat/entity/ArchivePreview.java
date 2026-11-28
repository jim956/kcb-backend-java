package cn.kcb.chat.entity;

import java.util.List;

public record ArchivePreview(String id, boolean reused, String state,
                             List<String> headers, List<ArchiveRow> rows) {
}