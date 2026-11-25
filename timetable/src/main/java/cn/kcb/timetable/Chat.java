package cn.kcb.timetable;

import com.mongodb.MongoException;
import com.mongodb.client.*;
import com.mongodb.client.model.*;
import java.time.Instant;
import java.util.*;
import java.util.regex.Pattern;
import org.bson.Document;
import org.springframework.context.annotation.Profile;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import static com.mongodb.client.model.Filters.*;
import static com.mongodb.client.model.Updates.*;

@Service
@Profile("mysql")
public class Chat {
    record Send(String clientId,String text,Long quote){}
    record Message(long seq,long sender,String text,String time,Long quote,String summary,int readBy){}
    private final MongoClient client;
    final MongoDatabase mongo;
    final Sharing sharing;
    private volatile boolean indexed;
    public Chat(MongoClient client,MongoTemplate template,Sharing sharing){
        this.client=client;this.mongo=template.getDb();this.sharing=sharing;
    }
    MongoCollection<Document> collection(String name){return mongo.getCollection(name);}
    private synchronized void indexes(){
        if(indexed)return;
        collection("messages").createIndex(Indexes.compoundIndex(Indexes.ascending("conversation","sender","clientId")),new IndexOptions().unique(true));
        collection("messages").createIndex(Indexes.ascending("conversation","seq"),new IndexOptions().unique(true));
        collection("receipts").createIndex(Indexes.ascending("conversation","position"));
        collection("notices").createIndex(Indexes.ascending("owner","read"));
        indexed=true;
    }
    List<Long> people(long viewer,String conversation){
        if(conversation==null) throw Sharing.denied();
        if(Pattern.matches("g[1-9][0-9]{0,17}",conversation))
            return sharing.members(viewer,Long.parseLong(conversation.substring(1)));
        if(Pattern.matches("f[1-9][0-9]{0,17}\\.[1-9][0-9]{0,17}",conversation)){
            String[] ids=conversation.substring(1).split("\\.");
            long a=Long.parseLong(ids[0]),b=Long.parseLong(ids[1]);
            if(a<b && (a==viewer||b==viewer) && sharing.connected(a,b))return List.of(a,b);
        }
        throw Sharing.denied();
    }
    List<String> visible(long owner){
        List<String> ids=new ArrayList<>();
        for(var f:sharing.friends(owner)) if(f.accepted()) ids.add("f"+Math.min(owner,f.otherId())+"."+Math.max(owner,f.otherId()));
        for(var g:sharing.groups(owner)) if(g.accepted())ids.add("g"+g.id());
        return ids;
    }
    Message send(long viewer,String id,Send send){
        var members=people(viewer,id);
        if(send.clientId()==null||send.clientId().isBlank()||send.clientId().length()>80||send.text()==null||send.text().isBlank()||send.text().length()>8000)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"消息为空或过长");
        indexes();
        var identity=and(eq("conversation",id),eq("sender",viewer),eq("clientId",send.clientId()));
        Document stored;
        try(var session=client.startSession()){
            stored=session.withTransaction(()->{
                var old=collection("messages").find(session,identity).first();
                if(old!=null)return old;
                var counter=collection("sequences").findOneAndUpdate(session,eq("_id",id),inc("seq",1L),
                        new FindOneAndUpdateOptions().upsert(true).returnDocument(ReturnDocument.AFTER));
                long seq=counter.getLong("seq");
                String summary=null;
                if(send.quote()!=null){
                    var source=collection("messages").find(session,and(eq("conversation",id),eq("seq",send.quote()))).first();
                    if(source==null)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"引用源不在会话内");
                    String text=source.getString("text");summary=text.substring(0,Math.min(80,text.length()));
                }
                var doc=new Document("_id",id+":"+seq).append("conversation",id).append("seq",seq).append("sender",viewer)
                        .append("clientId",send.clientId()).append("text",send.text()).append("time",Instant.now().toString())
                        .append("quote",send.quote()).append("summary",summary).append("indexed",false);
                collection("messages").insertOne(session,doc);
                for(long member:members)if(member!=viewer){
                    var notice=new Document("_id",id+":"+seq+":"+member).append("kind","message").append("owner",member)
                            .append("source",id).append("seq",seq).append("read",false).append("time",doc.getString("time")).append("pending",true);
                    collection("notices").insertOne(session,notice);
                }
                return doc;
            });
        }catch(MongoException e){
            if(e.getCode()!=11000)throw e;
            stored=collection("messages").find(identity).first();
            if(stored==null)throw e;
        }
        return view(stored,members);
    }
    Message view(Document doc,List<Long> members){
        long seq=doc.getLong("seq"),sender=doc.getLong("sender");
        long count=collection("receipts").countDocuments(and(eq("conversation",doc.getString("conversation")),
                in("owner",members),ne("owner",sender),gte("position",seq)));
        return new Message(seq,sender,doc.getString("text"),doc.getString("time"),doc.getLong("quote"),doc.getString("summary"),(int)count);
    }
    List<Message> page(long owner,String id,long after,int limit){
        var members=people(owner,id);
        List<Message> rows=new ArrayList<>();
        collection("messages").find(and(eq("conversation",id),gt("seq",after))).sort(Sorts.ascending("seq"))
                .limit(Math.max(1,Math.min(100,limit))).forEach(doc->rows.add(view(doc,members)));
        return rows;
    }
    long read(long owner,String id,long seq){
        people(owner,id);
        var last=collection("sequences").find(eq("_id",id)).first();
        long bounded=Math.min(Math.max(0,seq),last==null?0:last.getLong("seq"));
        var saved=collection("receipts").findOneAndUpdate(eq("_id",id+":"+owner),combine(max("position",bounded),
                setOnInsert("owner",owner),setOnInsert("conversation",id)),new FindOneAndUpdateOptions().upsert(true).returnDocument(ReturnDocument.AFTER));
        collection("notices").updateMany(and(eq("owner",owner),eq("source",id),eq("kind","message"),lte("seq",saved.getLong("position"))),set("read",true));
        return saved.getLong("position");
    }
}
