package cn.kcb.timetable;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.server.ResponseStatusException;

@Service
@Profile("mysql")
public class Knowledge {
    record Doc(String id,String fileId,String name,long version,String state,String error){}
    record Segment(String doc,long version,int page,int position,String text,String vector){}
    record Citation(String doc,long version,int page,int position,String text,String reason,double score){}
    record Request(String fileId){}
    record Find(String query,List<String> documents,boolean hyde,boolean graph){}
    private final JdbcClient db;
    private final AgentGateway gateway;
    private final TransactionTemplate tx;
    private final ObjectMapper json;
    private final boolean vectors;
    private final org.springframework.beans.factory.ObjectProvider<Projections> graph;
    public Knowledge(JdbcClient db,AgentGateway gateway,TransactionTemplate tx,ObjectMapper json,org.springframework.beans.factory.ObjectProvider<Projections> graph,@Value("${kcb.vectors:false}") boolean vectors){
        this.db=db;this.gateway=gateway;this.tx=tx;this.json=json;this.vectors=vectors;this.graph=graph;
    }
    List<Doc> list(long owner){return db.sql("SELECT id,file_id,name,version,state,error FROM knowledge_doc WHERE owner=? AND state<>'deleted' ORDER BY name").param(owner).query(Doc.class).list();}
    Doc doc(long owner,String id){return db.sql("SELECT id,file_id,name,version,state,error FROM knowledge_doc WHERE owner=? AND id=? AND state<>'deleted'")
            .params(owner,id).query(Doc.class).optional().orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));}
    private void event(String id,long version,boolean deleted){
        db.sql("INSERT INTO knowledge_event(id,doc,version,deleted) VALUES(?,?,?,?)").params(UUID.randomUUID().toString(),id,version,deleted).update();
    }
    String save(long owner,String auth,String existing,String fileId){
        var file=gateway.file(auth,fileId);
        if(!Set.of("text/plain","application/pdf").contains(file.type()))throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
        String id=existing==null?UUID.randomUUID().toString():existing;
        tx.executeWithoutResult(status->{
            if(existing==null)db.sql("INSERT INTO knowledge_doc(id,owner,file_id,name,version,state,payload,media_type) VALUES(?,?,?,?,1,'queued',?,?)")
                    .params(id,owner,fileId,file.name(),file.bytes(),file.type()).update();
            else{
                doc(owner,id);
                int changed=db.sql("UPDATE knowledge_doc SET file_id=?,name=?,version=version+1,state='queued',payload=?,media_type=?,claimed=NULL,error=NULL WHERE id=? AND owner=? AND state<>'deleted'")
                        .params(fileId,file.name(),file.bytes(),file.type(),id,owner).update();
                if(changed==0)throw new ResponseStatusException(HttpStatus.CONFLICT);
                db.sql("DELETE FROM knowledge_chunk WHERE doc=?").param(id).update();
                event(id,doc(owner,id).version()-1,true);
            }
        });
        return id;
    }
    void delete(long owner,String id){
        tx.executeWithoutResult(status->{
            if(db.sql("UPDATE knowledge_doc SET version=version+1,state='deleted',payload=NULL WHERE owner=? AND id=? AND state<>'deleted'").params(owner,id).update()==0)
                throw new ResponseStatusException(HttpStatus.NOT_FOUND);
            db.sql("DELETE FROM knowledge_chunk WHERE doc=?").param(id).update();
            event(id,db.sql("SELECT version FROM knowledge_doc WHERE id=?").param(id).query(Long.class).single(),true);
        });
    }
    record Work(String id,long version,byte[] payload,String mediaType,String name){}
    @Scheduled(fixedDelay=5000)
    void work(){
        var job=tx.execute(status->{
            var candidate=db.sql("""
              SELECT id,version,payload,media_type,name FROM knowledge_doc
              WHERE state='queued' OR (state IN ('parsing','indexing') AND claimed<CURRENT_TIMESTAMP-INTERVAL 15 MINUTE)
              LIMIT 1 FOR UPDATE SKIP LOCKED
              """).query(Work.class).optional();
            candidate.ifPresent(w->db.sql("UPDATE knowledge_doc SET state='parsing',claimed=CURRENT_TIMESTAMP WHERE id=?").param(w.id()).update());
            return candidate.orElse(null);
        });
        if(job==null)return;
        try{
            var form=new LinkedMultiValueMap<String,Object>();
            var headers=new HttpHeaders();headers.setContentType(MediaType.parseMediaType(job.mediaType()));
            headers.setContentDispositionFormData("file","source");
            form.add("file",new HttpEntity<>(new ByteArrayResource(job.payload()),headers));
            var blocks=gateway.agent.post().uri("/documents/parse").contentType(MediaType.MULTIPART_FORM_DATA).body(form).retrieve().body(JsonNode.class);
            if(blocks==null||blocks.isEmpty())throw new IllegalArgumentException("未提取到文本");
            db.sql("UPDATE knowledge_doc SET state='indexing' WHERE id=? AND version=?").params(job.id(),job.version()).update();
            List<Segment> parts=new ArrayList<>();
            for(var b:blocks){
                var text=b.path("text").asText();
                for(int i=0;i<text.length();i+=1000){
                    String part=text.substring(i,Math.min(i+1000,text.length()));
                    parts.add(new Segment(job.id(),job.version(),b.path("page").asInt(1),parts.size()+1,part,null));
                }
            }
            List<String> encoded=new ArrayList<>();
            if(vectors)for(int i=0;i<parts.size();i+=32){
                var batch=parts.subList(i,Math.min(i+32,parts.size()));
                JsonNode matrix=embed(batch.stream().map(Segment::text).toList());
                if(matrix.size()!=batch.size())throw new IllegalStateException("向量数量不符");
                matrix.forEach(v->encoded.add(v.toString()));
            }
            tx.executeWithoutResult(status->{
                if(db.sql("UPDATE knowledge_doc SET state='ready',payload=NULL WHERE id=? AND version=? AND state='indexing'").params(job.id(),job.version()).update()==0)return;
                for(int i=0;i<parts.size();i++){
                    var s=parts.get(i);
                    db.sql("INSERT INTO knowledge_chunk(doc,version,position,page,text,vector) VALUES(?,?,?,?,?,?)")
                            .params(Arrays.asList(s.doc(),s.version(),s.position(),s.page(),s.text(),vectors?encoded.get(i):null)).update();
                }
                event(job.id(),job.version(),false);
            });
        }catch(Exception e){
            db.sql("UPDATE knowledge_doc SET state='failed',error=? WHERE id=? AND version=?").params("解析或索引失败："+e.getClass().getSimpleName(),job.id(),job.version()).update();
        }
    }
    private JsonNode embed(List<String> texts){return gateway.agent.post().uri("/embeddings").body(Map.of("texts",texts)).retrieve().body(JsonNode.class);}
    private static Set<String> terms(String value){
        Set<String> terms=new HashSet<>();
        for(String token:value.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+")){
            if(token.isBlank())continue;
            terms.add(token);
            for(int i=0;i+1<token.length();i++)terms.add(token.substring(i,i+2));
        }
        return terms;
    }
    private double cosine(JsonNode a,JsonNode b){
        if(a==null||b==null||a.size()!=b.size())return 0;
        double dot=0,aa=0,bb=0;
        for(int i=0;i<a.size();i++){double x=a.get(i).asDouble(),y=b.get(i).asDouble();dot+=x*y;aa+=x*x;bb+=y*y;}
        return aa*bb==0?0:dot/Math.sqrt(aa*bb);
    }
    List<Citation> find(long owner,Find f){
        if(f.documents()==null||f.documents().isEmpty()||f.query()==null||f.query().isBlank())return List.of();
        String phrase=f.query();
        if(f.hyde())phrase=gateway.agent.post().uri("/hyde").body(Map.of("texts",List.of(phrase))).retrieve().body(JsonNode.class).path("text").asText();
        var words=terms(phrase);
        JsonNode vector=vectors?embed(List.of(phrase)).get(0):null;
        var projections=graph.getIfAvailable();
        var approved=list(owner).stream().filter(d->d.state().equals("ready") && f.documents().contains(d.id())).map(Doc::id).toList();
        var indexed=projections==null?Map.<String,Double>of():projections.keywords(owner,approved,phrase);
        List<Citation> hits=new ArrayList<>();
        for(String id:new LinkedHashSet<>(f.documents())){
            var doc=doc(owner,id);
            if(!doc.state().equals("ready"))continue;
            for(var s:db.sql("SELECT doc,version,page,position,text,vector FROM knowledge_chunk WHERE doc=? AND version=?")
                    .params(id,doc.version()).query(Segment.class).list()){
                long matched=words.stream().filter(w->s.text().toLowerCase(Locale.ROOT).contains(w)).count();
                double semantic=0;
                try{if(vector!=null && s.vector()!=null)semantic=cosine(vector,json.readTree(s.vector()));}catch(Exception e){throw new IllegalStateException(e);}
                double keyword=indexed.getOrDefault(id+":"+s.version()+":"+s.position(),0.0);
                if(keyword==0&&matched==0&&semantic<0.45)continue;
                hits.add(new Citation(id,s.version(),s.page(),s.position(),s.text(),doc.name()+" 第 "+s.page()+" 页"+(matched>0?"含查询词":"语义匹配"),matched+semantic+Math.log1p(keyword)));
            }
        }
        if(f.graph() && projections!=null){
            var paths=projections.related(owner,f.query());
            for(var path:paths){
                if(!path.domain().equals("document") || !f.documents().contains(path.source()))continue;
                var item=citation(owner,path.source(),path.version(),path.position());
                hits.removeIf(h->h.doc().equals(item.doc())&&h.position()==item.position());
                hits.add(new Citation(item.doc(),item.version(),item.page(),item.position(),item.text(),
                        path.teacher()+" → "+path.course()+" → "+path.location(),words.size()+1));
            }
        }
        return hits.stream().sorted(Comparator.comparingDouble(Citation::score).reversed()).limit(5).toList();
    }
    Segment citation(long owner,String id,long version,int position){
        doc(owner,id);
        return db.sql("SELECT c.doc,c.version,c.page,c.position,c.text,NULL AS vector FROM knowledge_chunk c JOIN knowledge_doc d ON d.id=c.doc AND d.version=c.version WHERE d.owner=? AND c.doc=? AND c.version=? AND c.position=? AND d.state='ready'")
                .params(owner,id,version,position).query(Segment.class).optional().orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}
