package cn.kcb.timetable.controller;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

@RestController
@RequestMapping("/api/demo/device")
public class DeviceController {
    @PostMapping("/upload")
    public Map<String, Long> upload(@RequestParam MultipartFile file) {
        return Map.of("receivedBytes", file.getSize());
    }

    @GetMapping(value = "/events", produces = "text/event-stream;charset=UTF-8")
    public StreamingResponseBody events() {
        return output -> {
            int id = 0;
            for (String message : List.of("第一段：已连接", "第二段：正在读取课表", "第三段：接收完成")) {
                output.write(("id: " + ++id + "\ndata: " + message + "\n\n")
                        .getBytes(StandardCharsets.UTF_8));
                output.flush();
                if (id < 3) {
                    try {
                        Thread.sleep(300);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new IOException("流已中断", e);
                    }
                }
            }
        };
    }
}