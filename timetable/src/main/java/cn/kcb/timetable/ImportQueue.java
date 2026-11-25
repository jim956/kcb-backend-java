package cn.kcb.timetable;

import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.*;

@Configuration
@Profile("mysql")
@EnableScheduling
public class ImportQueue {
    private static final String QUEUE="timetable.import";
    private final JdbcClient db;
    private final Imports imports;
    private final RabbitTemplate rabbit;
    public ImportQueue(JdbcClient db,Imports imports,RabbitTemplate rabbit) {
        this.db=db;this.imports=imports;this.rabbit=rabbit;
    }
    @Bean Queue importQueue(){return new Queue(QUEUE,true);}
    @Scheduled(fixedDelay=5000)
    public void dispatch(){
        var due=db.sql("""
                SELECT id FROM timetable_import WHERE state='queued' AND
                (dispatched IS NULL OR dispatched<CURRENT_TIMESTAMP-INTERVAL 2 MINUTE) LIMIT 16
                """).query(String.class).list();
        for(String id:due){
            rabbit.convertAndSend(QUEUE,id);
            db.sql("UPDATE timetable_import SET dispatched=CURRENT_TIMESTAMP WHERE id=? AND state='queued'").param(id).update();
        }
    }
    @RabbitListener(queues=QUEUE)
    public void consume(String id) {
        try{imports.parse(id);}catch(Exception e){
            String message=e.getMessage()==null?"无法解析文件":e.getMessage();
            db.sql("UPDATE timetable_import SET state='failed',error=?,version=version+1 WHERE id=? AND state='queued'")
                    .params(message.substring(0,Math.min(message.length(),500)),id).update();
        }
    }
}
