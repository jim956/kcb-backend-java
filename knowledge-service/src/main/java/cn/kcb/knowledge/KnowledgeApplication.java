package cn.kcb.knowledge;

import cn.kcb.common.feign.AuthClient;
import cn.kcb.common.feign.FileClient;
import cn.kcb.common.feign.TimetableClient;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication(scanBasePackages = {"cn.kcb.knowledge", "cn.kcb.common.web"})
@EnableDiscoveryClient
@EnableFeignClients(clients = {AuthClient.class, FileClient.class, TimetableClient.class})
@MapperScan("cn.kcb.knowledge.mapper")
@EnableScheduling
public class KnowledgeApplication {
    public static void main(String[] args) {
        SpringApplication.run(KnowledgeApplication.class, args);
    }
}