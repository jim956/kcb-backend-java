package cn.kcb.common.web;

import feign.FeignException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 把下游服务的 Feign 错误转换成当前服务对外的 HTTP 语义。
 */
@RestControllerAdvice
public class FeignExceptionHandler {
    @ExceptionHandler(FeignException.Unauthorized.class)
    public ResponseEntity<String> unauthorized(FeignException e) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("下游服务鉴权失败");
    }

    @ExceptionHandler(FeignException.Forbidden.class)
    public ResponseEntity<String> forbidden(FeignException e) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body("下游服务拒绝访问");
    }

    @ExceptionHandler(FeignException.NotFound.class)
    public ResponseEntity<String> notFound(FeignException e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body("下游服务资源不存在");
    }

    @ExceptionHandler(FeignException.class)
    public ResponseEntity<String> unavailable(FeignException e) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body("下游服务暂不可用");
    }
}