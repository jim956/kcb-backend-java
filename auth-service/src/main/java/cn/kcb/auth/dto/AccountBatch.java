package cn.kcb.auth.dto;

import java.util.List;

public record AccountBatch(List<Long> ids, String action) {
}