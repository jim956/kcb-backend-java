package cn.kcb.file.dto;

import java.util.List;

public record FilePolicy(String purpose, long maxBytes, List<String> extensions, long version) {
}