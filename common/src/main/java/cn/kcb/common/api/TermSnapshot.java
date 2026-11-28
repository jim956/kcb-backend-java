package cn.kcb.common.api;

public record TermSnapshot(long owner, long version, String state) {
}