package cn.kcb.timetable;

import java.util.*;
import org.bson.Document;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.*;
import com.mongodb.client.model.Sorts;
import static com.mongodb.client.model.Filters.*;
import static com.mongodb.client.model.Updates.set;

@Service
@Profile("mysql")
public class MessageSearch {
    record Filter(String query,String sender,String from,String to,String conversation,String archive){}
    record Hit(String source,String scope,long seq,String sender,String time,String text){}
    private final Chat chat;
    private final Archives archives;
    private final RestClient es;
    private boolean mapped;
    public MessageSearch(Chat chat,Archives archives,@Value("${kcb.search-url:http://localhost:9200}") String url){
        this.chat=chat;this.archives=archives;
        var factory=new SimpleClientHttpRequestFactory();factory.setConnectTimeout(1500);factory.setReadTimeout(5000);
        es=RestClient.builder().baseUrl(url).requestFactory(factory).build();
    }
    private void mapping(String source){
        var properties=new HashMap<String,Object>();
        for(String field:List.of("scope","sender","owner"))properties.put(field,Map.of("type","keyword"));
        properties.put("text",Map.of("type","text"));properties.put("seq",Map.of("type","long"));properties.put("time",Map.of("type","date"));
        try{es.put().uri("/kcb-"+source).body(Map.of("mappings",Map.of("properties",properties))).retrieve().toBodilessEntity();}
        catch(HttpClientErrorException e){if(!e.getResponseBodyAsString().contains("resource_already_exists_exception"))throw e;}
    }
    private static String collection(String source){return source.equals("chat")?"messages":"archive_rows";}
    @Scheduled(fixedDelay=5000)
    void index(){
        for(String source:List.of("chat","archive")){
            var rows=chat.collection(collection(source)).find(eq("indexed",false)).limit(100).into(new ArrayList<Document>());
            if(rows.isEmpty())continue;
            if(!mapped){mapping("chat");mapping("archive");mapped=true;}
            for(var r:rows){
                String path="/kcb-"+source+"/_doc/{id}?refresh=wait_for";
                boolean deleted=Boolean.TRUE.equals(r.getBoolean("deleted"));
                if(deleted){
                    try{es.delete().uri(path,r.getString("_id")).retrieve().toBodilessEntity();}catch(HttpClientErrorException.NotFound ignored){}
                }else{
                    var body=Map.of("scope",r.getString(source.equals("chat")?"conversation":"archive"),"sender",String.valueOf(r.get("sender")),
                            "owner",String.valueOf(r.get("owner")),"seq",r.getLong("seq"),"text",r.getString("text"),"time",r.getString("time"));
                    es.put().uri(path,r.getString("_id")).body(body).retrieve().toBodilessEntity();
                }
                chat.collection(collection(source)).updateOne(and(eq("_id",r.getString("_id")),deleted?eq("deleted",true):ne("deleted",true)),set("indexed",true));
            }
        }
    }
    private void allowed(long owner,String source,String scope){
        if(source.equals("chat"))chat.people(owner,scope);
        else if(source.equals("archive"))archives.owned(owner,scope);
        else throw Sharing.denied();
    }
    List<Hit> search(long owner,Filter f){
        List<Hit> out=new ArrayList<>();
        for(String source:List.of("chat","archive")){
            boolean chatDomain=source.equals("chat");
            if((chatDomain&&f.archive()!=null)||(!chatDomain&&f.conversation()!=null))continue;
            var scopes=chatDomain?chat.visible(owner):archives.list(owner).stream().map(d->d.getString("_id")).toList();
            String specific=chatDomain?f.conversation():f.archive();
            if(specific!=null)scopes=scopes.contains(specific)?List.of(specific):List.of();
            if(scopes.isEmpty())continue;
            List<Object> filters=new ArrayList<>();
            filters.add(Map.of("terms",Map.of("scope",scopes)));
            if(!chatDomain)filters.add(Map.of("term",Map.of("owner",Long.toString(owner))));
            if(f.sender()!=null&&!f.sender().isBlank())filters.add(Map.of("term",Map.of("sender",f.sender())));
            var range=new HashMap<String,String>();
            if(f.from()!=null&&!f.from().isBlank())range.put("gte",f.from());
            if(f.to()!=null&&!f.to().isBlank())range.put("lte",f.to());
            if(!range.isEmpty())filters.add(Map.of("range",Map.of("time",range)));
            var body=Map.of("size",50,"query",Map.of("bool",Map.of("must",Map.of("match",Map.of("text",f.query())),"filter",filters)));
            com.fasterxml.jackson.databind.JsonNode hits;
            try{hits=es.post().uri("/kcb-"+source+"/_search").body(body).retrieve().body(com.fasterxml.jackson.databind.JsonNode.class);}
            catch(HttpClientErrorException.NotFound e){continue;}
            for(var hit:hits.path("hits").path("hits")){
                var row=chat.collection(collection(source)).find(and(eq("_id",hit.path("_id").asText()),ne("deleted",true))).first();
                if(row==null)continue;
                String scope=row.getString(chatDomain?"conversation":"archive");
                allowed(owner,source,scope);
                out.add(hit(source,scope,row));
            }
        }
        return out;
    }
    private Hit hit(String source,String scope,Document row){return new Hit(source,scope,row.getLong("seq"),String.valueOf(row.get("sender")),row.getString("time"),row.getString("text"));}
    List<Hit> context(long owner,String source,String scope,long seq){
        allowed(owner,source,scope);
        var rows=chat.collection(collection(source));
        var filter=and(eq(source.equals("chat")?"conversation":"archive",scope),ne("deleted",true));
        List<Document> docs=rows.find(and(filter,lt("seq",seq))).sort(Sorts.descending("seq")).limit(3).into(new ArrayList<Document>());
        Collections.reverse(docs);
        rows.find(and(filter,gte("seq",seq))).sort(Sorts.ascending("seq")).limit(4).into(docs);
        return docs.stream().map(r->hit(source,scope,r)).toList();
    }
}
