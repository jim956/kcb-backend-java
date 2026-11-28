package cn.kcb.common.api;

import java.time.LocalTime;

public record Slot(int number, LocalTime startTime, LocalTime endTime) {
}