package cn.kcb.common.api;

import java.time.LocalDate;
import java.util.List;

public record NewTerm(String name, LocalDate monday, int weeks, String zone, List<Slot> slots) {
}