package cn.kcb.common.api;

import java.util.List;

public record Rule(long id, String course, int weekday, int firstSlot, int lastSlot,
                   List<Integer> weeks, String location, String teacher, Long courseId) {
}