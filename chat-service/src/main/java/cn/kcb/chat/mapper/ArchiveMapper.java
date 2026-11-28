package cn.kcb.chat.mapper;

import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.Indexes;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

@Component
public class ArchiveMapper {
    private final MongoDatabase database;
    private volatile boolean indexed;

    public ArchiveMapper(MongoTemplate template) {
        this.database = template.getDb();
    }

    public MongoCollection<Document> archives() {
        return database.getCollection("archives");
    }

    public MongoCollection<Document> rows() {
        return database.getCollection("archive_rows");
    }

    public synchronized void indexes() {
        if (indexed) {
            return;
        }
        archives().createIndex(
                Indexes.compoundIndex(Indexes.ascending("owner"), Indexes.ascending("state")));
        rows().createIndex(
                Indexes.compoundIndex(Indexes.ascending("archive"), Indexes.ascending("seq")),
                new IndexOptions().unique(true));
        rows().createIndex(
                Indexes.compoundIndex(Indexes.ascending("indexed"), Indexes.ascending("deleted")));
        indexed = true;
    }
}