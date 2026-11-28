package cn.kcb.knowledge.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration(proxyBeanMethods = false)
public class AgentClientConfig {
    @Bean
    public RestClient agentRestClient(@Value("${kcb.agent-url:http://localhost:8090}") String url,
                                      @Value("${KCB_AGENT_KEY:}") String key) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(2000);
        factory.setReadTimeout(330000);
        return RestClient.builder()
                .baseUrl(url)
                .requestFactory(factory)
                .defaultHeader("X-Agent-Key", key)
                .build();
    }
}