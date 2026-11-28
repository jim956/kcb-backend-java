package cn.kcb.timetable.config;

import cn.kcb.timetable.service.ImportService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ImportQueue {
    private final ImportService imports;
    private final cn.kcb.timetable.mapper.TimetableImportMapper mapper;
    private final RabbitTemplate rabbit;

    public ImportQueue(ImportService imports,
                       cn.kcb.timetable.mapper.TimetableImportMapper mapper,
                       RabbitTemplate rabbit) {
        this.imports = imports;
        this.mapper = mapper;
        this.rabbit = rabbit;
    }

    @Scheduled(fixedDelay = 5000)
    public void dispatch() {
        for (String id : mapper.due()) {
            rabbit.convertAndSend(RabbitConfig.IMPORT_QUEUE, id);
            mapper.dispatched(id);
        }
    }

    @RabbitListener(queues = RabbitConfig.IMPORT_QUEUE)
    public void consume(String id) {
        try {
            imports.parse(id);
        } catch (Exception e) {
            String message = e.getMessage() == null ? "无法解析文件" : e.getMessage();
            imports.fail(id, message);
        }
    }
}