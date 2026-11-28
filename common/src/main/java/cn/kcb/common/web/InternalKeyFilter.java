package cn.kcb.common.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * 仅允许携带正确 X-Internal-Key 的请求访问服务间接口。
 * /internal/ai/** 使用 X-Agent-Key，/internal/projections 使用 X-Projection-Key，单独校验。
 */
@Component
public class InternalKeyFilter extends OncePerRequestFilter {
    private final byte[] key;

    public InternalKeyFilter(@Value("${kcb.internal-key:}") String key) {
        this.key = key.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        boolean guarded = path.startsWith("/internal/")
                && !path.startsWith("/internal/ai/")
                && !path.startsWith("/internal/projections");
        if (guarded) {
            String provided = request.getHeader("X-Internal-Key");
            if (key.length == 0 || provided == null
                    || !MessageDigest.isEqual(key, provided.getBytes(StandardCharsets.UTF_8))) {
                response.sendError(HttpStatus.FORBIDDEN.value(), "内部调用凭据无效");
                return;
            }
        }
        chain.doFilter(request, response);
    }
}