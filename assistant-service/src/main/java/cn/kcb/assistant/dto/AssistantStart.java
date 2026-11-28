package cn.kcb.assistant.dto;

import cn.kcb.common.api.AvailabilityMatch;
import cn.kcb.common.api.SearchFilter;
import java.time.LocalDate;
import java.util.List;

public record AssistantStart(String branch, String text, String image, List<String> documents,
                             boolean hyde, boolean graph, Long termId, LocalDate weekOf,
                             AvailabilityMatch availability, SearchFilter chat) {
}