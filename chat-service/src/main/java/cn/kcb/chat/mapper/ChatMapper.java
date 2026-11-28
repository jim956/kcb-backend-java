package cn.kcb.chat.mapper;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.Indexes;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

@Component
public class ChatMapper {
    private final MongoClient client;
    private final MongoDatabase database;
    private volatile boolean indexed;

    public ChatMapper(MongoClient client, MongoTemplate template) {
        this.client = client;
        this.database = template.getDb();
    }

    public MongoClient client() {
        return client;
    }

    public MongoCollection<Document> messages() {
        return database.getCollection("messages");
    }

    public MongoCollection<Document> receipts() {
        return database.getCollection("receipts");
    }

    public MongoCollection<Document> sequences() {
        return database.getCollection("sequences");
    }

    public synchronized void indexes() {
        if (indexed) {
            return;
        }
        messages().createIndex(
                Indexes.compoundIndex(Indexes.ascending("conversation"), Indexes.ascending("sender"),
                        Indexes.ascending("clientId")),
                new IndexOptions().unique(true));
        messages().createIndex(
                Indexes.compoundIndex(Indexes.ascending("conversation"), Indexes.ascending("seq")),
                new IndexOptions().unique(true));
        receipts().createIndex(
                Indexes.compoundIndex(Indexes.ascending("conversation"), Indexes.ascending("position")));
        indexed = true;
    }
}