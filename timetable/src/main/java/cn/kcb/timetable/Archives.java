package cn.kcb.timetable;

import com.mongodb.client.*;
import com.mongodb.client.model.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import org.apache.commons.csv.*;
import org.bson.Document;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import static com.mongodb.client.model.Filters.*;
import static com.mongodb.client.model.Updates.*;

@Service
@Profile("mysql")
public class Archives {
    record Mapping(String sender,String time,String text,String zone,Map<String,String> aliases){}
    record Row(long line,String sender,String time,String text,String mapped,String instant,String error){}
    record Preview(String id,boolean reused,String state,List<String> headers,List<Row> rows){}
    private final Chat chat;
    private final MongoClient mongo;
    private final RestClient identity;
    public Archives(Chat chat,MongoClient mongo,@Value("${kcb.identity-url:http://localhost:8081}") String url){
        this.chat=chat;this.mongo=mongo;
        var factory=new SimpleClientHttpRequestFactory();factory.setConnectTimeout(2000);factory.setReadTimeout(15000);
        identity=RestClient.builder().baseUrl(url).requestFactory(factory).build();
    }
    Document owned(long owner,String id){
        var result=chat.collection("archives").find(and(eq("_id",id),eq("owner",owner),ne("state","deleted"))).first();
        if(result==null)throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return result;
    }
    Preview open(long owner,String auth,String file)throws Exception{
        var res=identity.get().uri("/api/files/{id}",file).header("Authorization",auth).retrieve().toEntity(byte[].class);
        if(!String.valueOf(res.getHeaders().getContentType()).startsWith("text/csv"))throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
        byte[] bytes=Objects.requireNonNull(res.getBody());
        String id=owner+"-"+HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        var old=chat.collection("archives").find(eq("_id",id)).first();
        boolean reused=old!=null && !"deleted".equals(old.getString("state"));
        if(!reused){
            String raw=new String(bytes,StandardCharsets.UTF_8);
            if(raw.startsWith("\ufeff"))raw=raw.substring(1);
            var doc=new Document("owner",owner).append("raw",raw).append("state","draft").append("fileId",file);
            chat.collection("archives").updateOne(and(eq("_id",id),or(eq("state","deleted"),exists("state",false))),
                    new Document("$set",doc),new UpdateOptions().upsert(true));
        }
        var doc=owned(owner,id);
        return new Preview(id,reused,doc.getString("state"),doc.getList("headers",String.class,headers(doc)),List.of());
    }
    private CSVParser csv(Document doc)throws IOException{
        return CSVParser.parse(doc.getString("raw"),CSVFormat.RFC4180.builder().setHeader().setSkipHeaderRecord(true).get());
    }
    private List<String> headers(Document doc)throws IOException{
        if(doc.getString("raw")==null)return List.of();
        try(var reader=csv(doc)){return reader.getHeaderNames();}
    }
    private static Instant timestamp(String s,ZoneId zone){
        try{return Instant.parse(s);}catch(DateTimeException ignored){}
        try{return OffsetDateTime.parse(s).toInstant();}catch(DateTimeException ignored){}
        return LocalDateTime.parse(s.strip().replace(' ','T'),DateTimeFormatter.ISO_LOCAL_DATE_TIME).atZone(zone).toInstant();
    }
    private static Row parse(CSVRecord r,Mapping m,ZoneId zone,long line){
        if(!r.isConsistent())return new Row(line,"","","","","","字段数与表头不符");
        String sender=r.get(m.sender()),time=r.get(m.time()),text=r.get(m.text());
        String name=m.aliases()==null?sender:m.aliases().getOrDefault(sender,sender);
        try{return new Row(line,sender,time,text,name,timestamp(time,zone).toString(),"");}
        catch(DateTimeException e){return new Row(line,sender,time,text,name,"","时间格式无效");}
    }
    Preview parse(long owner,String id,Mapping mapping,boolean confirm)throws Exception{
        var doc=owned(owner,id);
        if("ready".equals(doc.getString("state")))return new Preview(id,true,"ready",doc.getList("headers",String.class),List.of());
        ZoneId zone;
        try{zone=ZoneId.of(mapping.zone());}catch(Exception e){throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"未知时区");}
        List<Row> rows=new ArrayList<>();
        List<String> headers;
        try(var csv=csv(doc)){
            headers=csv.getHeaderNames();
            if(!headers.containsAll(List.of(mapping.sender(),mapping.time(),mapping.text())))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"列映射无效");
            long line=2;
            for(var record:csv){
                rows.add(parse(record,mapping,zone,line));
                line=csv.getCurrentLineNumber()+1;
            }
        }
        if(!confirm || rows.stream().anyMatch(r->!r.error().isEmpty()))return new Preview(id,false,"draft",headers,rows);
        try(var session=mongo.startSession()){
            session.withTransaction(()->{
                var locked=chat.collection("archives").findOneAndUpdate(session,and(eq("_id",id),eq("owner",owner),eq("state","draft")),
                        combine(set("state","ready"),set("headers",headers),unset("raw")));
                if(locked==null){owned(owner,id);return null;}
                for(var r:rows){
                    var entry=new Document("_id",id+":"+r.line()).append("archive",id).append("owner",owner).append("seq",r.line())
                            .append("sender",r.mapped()).append("rawSender",r.sender()).append("rawTime",r.time()).append("text",r.text())
                            .append("time",r.instant()).append("indexed",false);
                    chat.collection("archive_rows").replaceOne(session,eq("_id",entry.get("_id")),entry,new ReplaceOptions().upsert(true));
                }
                return null;
            });
        }
        return new Preview(id,false,"ready",headers,List.of());
    }
    void delete(long owner,String id){
        owned(owner,id);
        try(var session=mongo.startSession()){
            session.withTransaction(()->{
                chat.collection("archives").updateOne(session,and(eq("_id",id),eq("owner",owner)),combine(set("state","deleted"),unset("raw")));
                chat.collection("archive_rows").updateMany(session,eq("archive",id),combine(set("deleted",true),set("indexed",false)));
                return null;
            });
        }
    }
    List<Document> list(long owner){
        var items=chat.collection("archives").find(and(eq("owner",owner),ne("state","deleted")))
                .projection(com.mongodb.client.model.Projections.include("_id","state","fileId")).into(new ArrayList<Document>());
        for(var item:items) if("ready".equals(item.getString("state"))) {
            boolean pending=chat.collection("archive_rows").find(and(eq("archive",item.getString("_id")),eq("indexed",false))).limit(1).first()!=null;
            item.put("indexState",pending?"索引中":"可搜索");
        }
        return items;
    }
}
