package cn.kcb.timetable;

import com.fasterxml.jackson.databind.*;
import com.xxl.job.core.handler.annotation.XxlJob;
import com.xxl.job.core.executor.impl.XxlJobSpringExecutor;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.regex.*;
import java.text.Normalizer;
import org.neo4j.driver.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@Profile("mysql")
@ConditionalOnProperty(name="kcb.projections",havingValue="true")
public class Projections {
    record Event(String id,String domain,String doc,long version,boolean deleted){}
    record Snapshot(long owner,long version,String state){}
    record Piece(int position,int page,String text,String course,String teacher,String location){}
    record GraphHit(String source,String domain,long version,int position,int page,String teacher,String course,String location){}
    private final JdbcClient db;private final KafkaTemplate<String,String> kafka;private final ObjectMapper json;
    private final Driver neo;private final RestClient es;private final CurrentUser users;private final String secret;
    public Projections(JdbcClient db,KafkaTemplate<String,String> kafka,ObjectMapper json,Driver neo,CurrentUser users,
                       @Value("${KCB_PROJECTION_KEY}")String secret,@Value("${kcb.search-url:http://localhost:9200}")String url){
        this.db=db;this.kafka=kafka;this.json=json;this.neo=neo;this.users=users;this.secret=secret;
        var factory=new SimpleClientHttpRequestFactory();factory.setConnectTimeout(2000);factory.setReadTimeout(10000);
        es=RestClient.builder().baseUrl(url).requestFactory(factory).build();
    }
    @Scheduled(fixedDelay=5000)
    @XxlJob("publishProjectionEvents")
    public void publish()throws Exception{
        for(var e:db.sql("SELECT id,domain,doc,version,deleted FROM knowledge_event WHERE sent=FALSE LIMIT 100").query(Event.class).list()){
            kafka.send("kcb.sources",e.domain()+":"+e.doc(),json.writeValueAsString(e)).get(10,TimeUnit.SECONDS);
            db.sql("UPDATE knowledge_event SET sent=TRUE WHERE id=?").param(e.id()).update();
        }
    }
    @XxlJob("reconcileProjectionSources")
    public void reconcile(){
        for(String domain:List.of("term","document")){
            String table=domain.equals("term")?"term":"knowledge_doc";
            String deleted=domain.equals("term")?"FALSE":"s.state='deleted'";
            String ready=domain.equals("term")?"TRUE":"s.state IN ('ready','deleted')";
            db.sql("INSERT INTO knowledge_event(id,doc,version,deleted,domain) SELECT UUID(),CAST(s.id AS CHAR),s.version,"+deleted+
                    ",? FROM "+table+" s LEFT JOIN projection_checkpoint p ON p.domain=? AND p.source_id=CAST(s.id AS CHAR) WHERE "+ready+
                    " AND (p.version IS NULL OR p.version<s.version)").params(domain,domain).update();
        }
    }
    private Snapshot snapshot(String domain,String id,boolean lock){
        String sql=domain.equals("term")?"SELECT owner,version,'ready' AS state FROM term WHERE id=?":
                "SELECT owner,version,state FROM knowledge_doc WHERE id=?";
        return db.sql(sql+(lock?" FOR UPDATE":"")).param(id).query(Snapshot.class).optional().orElse(null);
    }
    private static String field(String text,String key){
        var m=Pattern.compile("(?:"+key+")[：:]\\s*([^，,；;\\s。]+)").matcher(text);
        return m.find()?m.group(1):"";
    }
    private static String normalized(String v){return Normalizer.normalize(Objects.toString(v,""),Normalizer.Form.NFKC).strip();}
    private List<Piece> pieces(Event e){
        if(e.domain().equals("term"))
            return db.sql("SELECT r.id AS position,1 AS page,c.name AS text,c.name AS course,c.teacher,r.location FROM course_rule r JOIN course c ON c.id=r.course_id WHERE r.term_id=?").param(e.doc()).query(Piece.class).list();
        return db.sql("SELECT position,page,text FROM knowledge_chunk WHERE doc=? AND version=?").params(e.doc(),e.version())
                .query((r,i)->{String t=r.getString("text");return new Piece(r.getInt("position"),r.getInt("page"),t,
                        field(t,"课程|课程名"),field(t,"教师|老师"),field(t,"地点|教室"));}).list();
    }
    @PostMapping("/internal/projections")
    @Transactional
    public void apply(@RequestHeader("X-Projection-Key")String key,@RequestBody Event e){
        if(!MessageDigest.isEqual(secret.getBytes(StandardCharsets.UTF_8),key.getBytes(StandardCharsets.UTF_8)))throw Sharing.denied();
        if(!Set.of("document","term").contains(e.domain()))throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        var source=snapshot(e.domain(),e.doc(),true);
        if(source==null)return;
        // 旧事件只能触发清理旧版本；不能用旧事件覆盖新材料。
        if(e.version()>source.version() || (e.version()<source.version() && !e.deleted()))return;
        var version=db.sql("SELECT version FROM projection_checkpoint WHERE domain=? AND source_id=?").params(e.domain(),e.doc()).query(Long.class).optional();
        if(version.isPresent() && version.get()>=e.version())return;
        boolean remove=e.deleted() || source.state().equals("deleted");
        String sourceId=e.domain()+":"+e.doc();
        var params=Map.<String,Object>of("source",sourceId,"version",e.version(),"owner",source.owner());
        try(var session=neo.session()){
            session.executeWrite(tx->{
                tx.run("MATCH (x:Evidence {source:$source}) WHERE x.version <= $version DETACH DELETE x",params).consume();
                if(!remove && source.state().equals("ready"))for(var p:pieces(e)){
                    Map<String,Object> map=new HashMap<>(params);
                    map.put("position",p.position());map.put("page",p.page());map.put("course",normalized(p.course()));
                    map.put("teacher",normalized(p.teacher()));map.put("location",normalized(p.location()));
                    tx.run("""
                        CREATE (x:Evidence {source:$source,version:$version,owner:$owner,position:$position,page:$page,course:$course,teacher:$teacher,location:$location})
                        FOREACH (ignore IN CASE WHEN $teacher='' THEN [] ELSE [1] END |
                          MERGE (t:Teacher {owner:$owner,source:$source,name:$teacher})
                          CREATE (t)-[:TEACHES {owner:$owner,source:$source,position:$position}]->(x))
                        FOREACH (ignore IN CASE WHEN $location='' THEN [] ELSE [1] END |
                          MERGE (l:Location {owner:$owner,name:$location})
                          CREATE (x)-[:MEETS_AT {owner:$owner,source:$source,position:$position}]->(l))
                        """,map).consume();
                }
                return null;
            });
        }
        if(e.domain().equals("document")){
            try{es.post().uri("/kcb-documents/_delete_by_query?refresh=true").body(Map.of("query",Map.of("term",Map.of("doc.keyword",e.doc())))).retrieve().toBodilessEntity();}
            catch(HttpClientErrorException.NotFound ignored){}
            if(!remove && source.state().equals("ready"))for(var p:pieces(e)){
                es.put().uri("/kcb-documents/_doc/{id}",e.doc()+":"+p.position()).body(Map.of("doc",e.doc(),"version",e.version(),"owner",source.owner(),
                        "page",p.page(),"position",p.position(),"text",p.text())).retrieve().toBodilessEntity();
            }
        }
        db.sql("INSERT INTO projection_checkpoint VALUES(?,?,?,?,?) ON DUPLICATE KEY UPDATE version=VALUES(version),deleted=VALUES(deleted),event_id=VALUES(event_id)")
                .params(e.domain(),e.doc(),e.version(),remove,e.id()).update();
    }
    @GetMapping("/api/knowledge/graph")
    List<GraphHit> graph(@RequestHeader("Authorization")String auth,@RequestParam String teacher){return graph(users.id(auth),teacher);}
    Map<String,Double> keywords(long owner,List<String> allowed,String question){
        if(allowed.isEmpty())return Map.of();
        var filters=List.of(Map.of("terms",Map.of("doc.keyword",allowed)),Map.of("term",Map.of("owner",owner)));
        var bool=Map.of("must",Map.of("match",Map.of("text",question)),"filter",filters);
        Map<String,Double> scores=new HashMap<>();
        try{
            var response=es.post().uri("/kcb-documents/_search").body(Map.of("size",30,"query",Map.of("bool",bool)))
                    .retrieve().body(JsonNode.class);
            for(var hit:response.path("hits").path("hits")){
                var source=hit.path("_source");
                String key=source.path("doc").asText()+":"+source.path("version").asLong()+":"+source.path("position").asInt();
                scores.put(key,hit.path("_score").asDouble());
            }
        }catch(HttpClientErrorException.NotFound ignored){}
        return scores;
    }
    List<GraphHit> related(long owner,String question){
        List<GraphHit> result=new ArrayList<>();
        try(var session=neo.session()){
            var names=session.run("MATCH (t:Teacher {owner:$owner}) WHERE $question CONTAINS t.name RETURN DISTINCT t.name AS name LIMIT 8",
                    Map.of("owner",owner,"question",question)).list();
            for(var node:names) result.addAll(graph(owner,node.get("name").asString()));
        }
        return result;
    }
    List<GraphHit> graph(long owner,String teacher){
        List<GraphHit> hits=new ArrayList<>();
        try(var session=neo.session()){
            var records=session.run("""
                    MATCH (t:Teacher {owner:$owner,name:$teacher})-[:TEACHES]->(x:Evidence)-[:MEETS_AT]->(l:Location)
                    RETURN x.source AS source,x.version AS version,x.position AS position,x.page AS page,x.course AS course,l.name AS location
                    """,Map.of("owner",owner,"teacher",normalized(teacher))).list();
            for(var r:records){
                String[] source=r.get("source").asString().split(":",2);
                var current=snapshot(source[0],source[1],false);
                if(current==null||current.owner()!=owner||!current.state().equals("ready")||current.version()!=r.get("version").asLong())continue;
                hits.add(new GraphHit(source[1],source[0],current.version(),r.get("position").asInt(),r.get("page").asInt(),teacher,r.get("course").asString(),r.get("location").asString()));
            }
        }
        return hits;
    }
    @Bean @ConditionalOnProperty(name="kcb.xxl-admin")
    static XxlJobSpringExecutor executor(@Value("${kcb.xxl-admin}")String admin,@Value("${KCB_XXL_TOKEN}")String token){
        var executor=new XxlJobSpringExecutor();executor.setAdminAddresses(admin);executor.setAccessToken(token);executor.setAppname("kcb-projections");return executor;
    }
}
