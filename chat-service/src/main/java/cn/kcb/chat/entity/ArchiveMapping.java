package cn.kcb.chat.entity;

import java.util.Map;

public record ArchiveMapping(String sender, String time, String text, String zone,
                             Map<String, String> aliases) {
}