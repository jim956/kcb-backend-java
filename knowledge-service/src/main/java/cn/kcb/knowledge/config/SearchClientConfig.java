package cn.kcb.knowledge.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration(proxyBeanMethods = false)
public class SearchClientConfig {
    @Bean
    public RestClient searchRestClient(@Value("${kcb.search-url:http://localhost:9200}") String url) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(2000);
        factory.setReadTimeout(10000);
        return RestClient.builder().baseUrl(url).requestFactory(factory).build();
    }
}