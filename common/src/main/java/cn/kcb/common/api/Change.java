package cn.kcb.common.api;

import java.time.LocalDate;

public record Change(LocalDate originalDate, LocalDate targetDate, Integer firstSlot, Integer lastSlot) {
}