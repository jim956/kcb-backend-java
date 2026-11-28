package cn.kcb.timetable;

import cn.kcb.common.feign.AuthClient;
import cn.kcb.common.feign.FileClient;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication(scanBasePackages = {"cn.kcb.timetable", "cn.kcb.common.web"})
@EnableDiscoveryClient
@EnableFeignClients(clients = {AuthClient.class, FileClient.class})
@MapperScan("cn.kcb.timetable.mapper")
@EnableScheduling
public class TimetableApplication {
    public static void main(String[] args) {
        SpringApplication.run(TimetableApplication.class, args);
    }
}