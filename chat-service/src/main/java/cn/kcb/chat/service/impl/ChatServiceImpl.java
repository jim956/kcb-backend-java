package cn.kcb.chat.service.impl;

import cn.kcb.chat.entity.ChatMessage;
import cn.kcb.chat.entity.SendMessage;
import cn.kcb.chat.mapper.ChatMapper;
import cn.kcb.chat.mapper.NoticeMapper;
import cn.kcb.chat.service.ChatService;
import cn.kcb.common.feign.SocialClient;
import com.mongodb.MongoException;
import com.mongodb.client.model.FindOneAndUpdateOptions;
import com.mongodb.client.model.ReturnDocument;
import com.mongodb.client.model.Sorts;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.bson.Document;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import static com.mongodb.client.model.Filters.and;
import static com.mongodb.client.model.Filters.eq;
import static com.mongodb.client.model.Filters.gte;
import static com.mongodb.client.model.Filters.gt;
import static com.mongodb.client.model.Filters.in;
import static com.mongodb.client.model.Filters.lte;
import static com.mongodb.client.model.Filters.ne;
import static com.mongodb.client.model.Updates.combine;
import static com.mongodb.client.model.Updates.inc;
import static com.mongodb.client.model.Updates.max;
import static com.mongodb.client.model.Updates.set;
import static com.mongodb.client.model.Updates.setOnInsert;

@Service
public class ChatServiceImpl implements ChatService {
    private final ChatMapper chat;
    private final NoticeMapper notices;
    private final SocialClient social;

    public ChatServiceImpl(ChatMapper chat, NoticeMapper notices, SocialClient social) {
        this.chat = chat;
        this.notices = notices;
        this.social = social;
    }

    @Override
    public List<String> visible(long owner) {
        return social.visible(owner);
    }

    @Override
    public List<Long> members(long viewer, String conversation) {
        return social.conversationMembers(viewer, conversation);
    }

    @Override
    public void check(long viewer, String conversation) {
        members(viewer, conversation);
    }

    @Override
    public ChatMessage send(long viewer, String conversation, SendMessage message) {
        List<Long> members = members(viewer, conversation);
        if (message.clientId() == null || message.clientId().isBlank()
                || message.clientId().length() > 80 || message.text() == null
                || message.text().isBlank() || message.text().length() > 8000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "消息为空或过长");
        }
        chat.indexes();
        var identity = and(eq("conversation", conversation), eq("sender", viewer),
                eq("clientId", message.clientId()));
        Document stored;
        List<String> noticeIds = new ArrayList<>();
        try (var session = chat.client().startSession()) {
            stored = session.withTransaction(() -> {
                var old = chat.messages().find(session, identity).first();
                if (old != null) {
                    return old;
                }
                var counter = chat.sequences().findOneAndUpdate(session, eq("_id", conversation),
                        inc("seq", 1L),
                        new FindOneAndUpdateOptions().upsert(true)
                                .returnDocument(ReturnDocument.AFTER));
                long seq = counter.getLong("seq");
                String summary = null;
                if (message.quote() != null) {
                    var source = chat.messages().find(session,
                            and(eq("conversation", conversation), eq("seq", message.quote()))).first();
                    if (source == null) {
                        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "引用源不在会话内");
                    }
                    String text = source.getString("text");
                    summary = text.substring(0, Math.min(80, text.length()));
                }
                var doc = new Document("_id", conversation + ":" + seq)
                        .append("conversation", conversation)
                        .append("seq", seq)
                        .append("sender", viewer)
                        .append("clientId", message.clientId())
                        .append("text", message.text())
                        .append("time", Instant.now().toString())
                        .append("quote", message.quote())
                        .append("summary", summary)
                        .append("indexed", false);
                chat.messages().insertOne(session, doc);
                for (long member : members) {
                    if (member == viewer) {
                        continue;
                    }
                    String noticeId = conversation + ":" + seq + ":" + member;
                    var notice = new Document("_id", noticeId)
                            .append("kind", "message")
                            .append("owner", member)
                            .append("source", conversation)
                            .append("seq", seq)
                            .append("read", false)
                            .append("time", doc.getString("time"))
                            .append("pending", true);
                    notices.notices().insertOne(session, notice);
                    noticeIds.add(noticeId);
                }
                return doc;
            });
        } catch (MongoException e) {
            if (e.getCode() != 11000) {
                throw e;
            }
            stored = chat.messages().find(identity).first();
            if (stored == null) {
                throw e;
            }
        }
        return view(stored, members);
    }

    private ChatMessage view(Document doc, List<Long> members) {
        long seq = doc.getLong("seq");
        long sender = doc.getLong("sender");
        long count = chat.receipts().countDocuments(and(
                eq("conversation", doc.getString("conversation")),
                in("owner", members),
                ne("owner", sender),
                gte("position", seq)));
        return new ChatMessage(seq, sender, doc.getString("text"), doc.getString("time"),
                doc.getLong("quote"), doc.getString("summary"), (int) count);
    }

    @Override
    public List<ChatMessage> page(long owner, String conversation, long after, int limit) {
        List<Long> members = members(owner, conversation);
        List<ChatMessage> rows = new ArrayList<>();
        chat.messages().find(and(eq("conversation", conversation), gt("seq", after)))
                .sort(Sorts.ascending("seq"))
                .limit(Math.max(1, Math.min(100, limit)))
                .forEach(doc -> rows.add(view(doc, members)));
        return rows;
    }

    @Override
    public long read(long owner, String conversation, long seq) {
        members(owner, conversation);
        var last = chat.sequences().find(eq("_id", conversation)).first();
        long bounded = Math.min(Math.max(0, seq), last == null ? 0 : last.getLong("seq"));
        var saved = chat.receipts().findOneAndUpdate(
                eq("_id", conversation + ":" + owner),
                combine(max("position", bounded),
                        setOnInsert("owner", owner),
                        setOnInsert("conversation", conversation)),
                new FindOneAndUpdateOptions().upsert(true)
                        .returnDocument(ReturnDocument.AFTER));
        notices.notices().updateMany(and(
                        eq("owner", owner),
                        eq("source", conversation),
                        eq("kind", "message"),
                        lte("seq", saved.getLong("position"))),
                set("read", true));
        return saved.getLong("position");
    }
}