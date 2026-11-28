package cn.kcb.common.feign;

import cn.kcb.common.api.SearchFilter;
import cn.kcb.common.api.SearchHit;
import cn.kcb.common.config.InternalFeignConfiguration;
import java.util.List;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "kcb-chat", contextId = "chatClient", path = "/internal/chat",
        configuration = InternalFeignConfiguration.class)
public interface ChatClient {
    @PostMapping("/search")
    List<SearchHit> search(@RequestParam("owner") long owner, @RequestBody SearchFilter filter);

    @GetMapping("/context")
    List<SearchHit> context(@RequestParam("owner") long owner,
                            @RequestParam("source") String source,
                            @RequestParam("scope") String scope,
                            @RequestParam("seq") long seq);
}