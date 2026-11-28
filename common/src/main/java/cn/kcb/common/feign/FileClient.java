package cn.kcb.common.feign;

import cn.kcb.common.config.InternalFeignConfiguration;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

@FeignClient(name = "kcb-file", contextId = "fileClient",
        configuration = InternalFeignConfiguration.class)
public interface FileClient {
    @GetMapping("/api/files/{id}")
    ResponseEntity<byte[]> file(@RequestHeader("Authorization") String authorization,
                                @PathVariable("id") String id);
}