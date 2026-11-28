package cn.kcb.chat.mapper;

import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.Indexes;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

@Component
public class NoticeMapper {
    private final MongoDatabase database;
    private volatile boolean indexed;

    public NoticeMapper(MongoTemplate template) {
        this.database = template.getDb();
    }

    public MongoCollection<Document> notices() {
        return database.getCollection("notices");
    }

    public synchronized void indexes() {
        if (indexed) {
            return;
        }
        notices().createIndex(
                Indexes.compoundIndex(Indexes.ascending("owner"), Indexes.ascending("read")));
        notices().createIndex(new Document("pending", 1));
        indexed = true;
    }
}