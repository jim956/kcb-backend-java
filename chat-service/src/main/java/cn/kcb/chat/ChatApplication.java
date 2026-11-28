package cn.kcb.chat;

import cn.kcb.common.feign.AuthClient;
import cn.kcb.common.feign.FileClient;
import cn.kcb.common.feign.SocialClient;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication(scanBasePackages = {"cn.kcb.chat", "cn.kcb.common.web"})
@EnableDiscoveryClient
@EnableFeignClients(clients = {AuthClient.class, SocialClient.class, FileClient.class})
@EnableScheduling
public class ChatApplication {
    public static void main(String[] args) {
        SpringApplication.run(ChatApplication.class, args);
    }
}