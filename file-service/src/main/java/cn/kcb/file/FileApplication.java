package cn.kcb.file;

import cn.kcb.common.feign.AuthClient;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication(scanBasePackages = {"cn.kcb.file", "cn.kcb.common.web"})
@EnableDiscoveryClient
@EnableFeignClients(clients = AuthClient.class)
@MapperScan("cn.kcb.file.mapper")
public class FileApplication {
    public static void main(String[] args) {
        SpringApplication.run(FileApplication.class, args);
    }
}