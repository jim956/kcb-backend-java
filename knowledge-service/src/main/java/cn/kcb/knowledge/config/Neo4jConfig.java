package cn.kcb.knowledge.config;

import org.neo4j.driver.AuthTokens;
import org.neo4j.driver.Driver;
import org.neo4j.driver.GraphDatabase;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class Neo4jConfig {
    @Bean(destroyMethod = "close")
    public Driver neo4jDriver(@Value("${kcb.neo4j-uri:bolt://localhost:7687}") String uri,
                              @Value("${kcb.neo4j-username:neo4j}") String username,
                              @Value("${kcb.neo4j-password:12345678}") String password) {
        return GraphDatabase.driver(uri, AuthTokens.basic(username, password));
    }
}