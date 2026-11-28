package cn.kcb.assistant.dto;

import java.util.List;

public record Evidence(String title, List<String> lines) {
}