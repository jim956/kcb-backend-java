package cn.kcb.common.api;

import java.util.List;

public record MatchResult(int participants, boolean covered, List<Long> missing, List<Gap> free) {
}