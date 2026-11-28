package cn.kcb.assistant;

import cn.kcb.common.feign.AuthClient;
import cn.kcb.common.feign.ChatClient;
import cn.kcb.common.feign.FileClient;
import cn.kcb.common.feign.KnowledgeClient;
import cn.kcb.common.feign.SocialClient;
import cn.kcb.common.feign.TimetableClient;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication(scanBasePackages = {"cn.kcb.assistant", "cn.kcb.common.web"})
@EnableDiscoveryClient
@EnableFeignClients(clients = {AuthClient.class, FileClient.class, TimetableClient.class,
        SocialClient.class, ChatClient.class, KnowledgeClient.class})
@MapperScan("cn.kcb.assistant.mapper")
@EnableScheduling
public class AssistantApplication {
    public static void main(String[] args) {
        SpringApplication.run(AssistantApplication.class, args);
    }
}