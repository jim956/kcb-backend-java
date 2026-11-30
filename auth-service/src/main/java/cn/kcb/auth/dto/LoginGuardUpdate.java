package cn.kcb.auth.dto;

public record LoginGuardUpdate(Integer maxFailures, Integer windowSeconds, Long version) {
}