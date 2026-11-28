package cn.kcb.common.api;

import java.util.List;

public record Shared(long member, String state, List<Period> periods) {
}