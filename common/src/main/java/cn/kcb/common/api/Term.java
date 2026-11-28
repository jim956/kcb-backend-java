package cn.kcb.common.api;

import java.time.LocalDate;

public record Term(long id, String name, LocalDate monday, int weeks, String zone, long version) {
}