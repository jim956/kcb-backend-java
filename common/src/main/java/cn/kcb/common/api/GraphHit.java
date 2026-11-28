package cn.kcb.common.api;

public record GraphHit(String source, String domain, long version, int position, int page,
                       String teacher, String course, String location) {
}