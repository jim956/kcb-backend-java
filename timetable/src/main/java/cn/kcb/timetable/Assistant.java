package cn.kcb.timetable;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.*;
import com.fasterxml.jackson.databind.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import jakarta.annotation.PreDestroy;

@Service
@Profile("mysql")
public class Assistant {
    record Room(String id,String title){}
    record Branch(String id,String room,String head,String running){}
    record Message(String id,String room,String parent,String role,String content,String attachment,String checkpoint,String sources){}
    record Start(String branch,String text,String image,List<String> documents,boolean hyde,boolean graph,Long termId,LocalDate weekOf,
                 Sharing.Match availability,MessageSearch.Filter chat){}
    record Run(String id,String branch,String state,String answer,String error){}
    record Event(long seq,String type,String body,String time){}
    private final JdbcClient db;
    private final TransactionTemplate tx;
    private final ObjectMapper json;
    private final AgentGateway gateway;
    private final Sharing sharing;
    private final Schedule schedule;
    private final MessageSearch search;
    private final Knowledge kb;
    private final int quota;
    private final ExecutorService workers=new ThreadPoolExecutor(2,4,30,TimeUnit.SECONDS,new ArrayBlockingQueue<>(16));
    public Assistant(JdbcClient db,TransactionTemplate tx,ObjectMapper json,AgentGateway gateway,Sharing sharing,
                     Schedule schedule,MessageSearch search,Knowledge kb,@Value("${kcb.ai-daily-limit:30}")int quota){
        this.db=db;this.tx=tx;this.json=json;this.gateway=gateway;this.sharing=sharing;this.schedule=schedule;this.search=search;this.kb=kb;this.quota=quota;
    }
    private static String id(){return UUID.randomUUID().toString();}
    private static ResponseStatusException missing(){return new ResponseStatusException(HttpStatus.NOT_FOUND);}
    private static ResponseStatusException bad(String s){return new ResponseStatusException(HttpStatus.BAD_REQUEST,s);}
    private String encode(Object o){try{return json.writeValueAsString(o);}catch(Exception e){throw new IllegalStateException(e);}}
    List<Room> rooms(long owner){return db.sql("SELECT id,title FROM ai_room WHERE owner=? ORDER BY created DESC").param(owner).query(Room.class).list();}
    Branch room(long owner,String title){
        if(title==null||title.isBlank()||title.length()>120)throw bad("请填写会话标题");
        return tx.execute(status->{
            String room=id(),branch=id();
            db.sql("INSERT INTO ai_room(id,owner,title) VALUES(?,?,?)").params(room,owner,title).update();
            db.sql("INSERT INTO ai_branch(id,room) VALUES(?,?)").params(branch,room).update();
            return new Branch(branch,room,null,null);
        });
    }
    private void roomOwner(long owner,String room){
        if(db.sql("SELECT COUNT(*) FROM ai_room WHERE id=? AND owner=?").params(room,owner).query(Integer.class).single()==0)throw missing();
    }
    List<Branch> branches(long owner,String room){roomOwner(owner,room);return db.sql("SELECT id,room,head,running FROM ai_branch WHERE room=? ORDER BY id").param(room).query(Branch.class).list();}
    Branch branch(long owner,String room,String anchor){
        roomOwner(owner,room);
        if(db.sql("SELECT COUNT(*) FROM ai_message WHERE room=? AND id=?").params(room,anchor).query(Integer.class).single()!=1)throw missing();
        String branch=id();
        db.sql("INSERT INTO ai_branch(id,room,head) VALUES(?,?,?)").params(branch,room,anchor).update();
        return new Branch(branch,room,anchor,null);
    }
    Branch get(long owner,String id,boolean lock){
        return db.sql("SELECT b.* FROM ai_branch b JOIN ai_room r ON r.id=b.room WHERE b.id=? AND r.owner=?"+(lock?" FOR UPDATE":""))
                .params(id,owner).query(Branch.class).optional().orElseThrow(Assistant::missing);
    }
    private List<Message> chain(String room,String head){
        List<Message> list=new ArrayList<>();
        while(head!=null){
            var m=db.sql("SELECT * FROM ai_message WHERE room=? AND id=?").params(room,head).query(Message.class).single();
            list.add(m);head=m.parent();
        }
        Collections.reverse(list);return list;
    }
    record History(String id,String parent,String role,String content,String attachment,boolean hasSources){}
    record Reference(String domain,int index,String label){}
    record Evidence(String title,List<String> lines){}
    List<History> history(long owner,String branch){
        var b=get(owner,branch,false);
        return chain(b.room(),b.head()).stream().map(m->new History(m.id(),m.parent(),m.role(),m.content(),
                m.attachment(),m.sources()!=null && !m.sources().equals("{}"))).toList();
    }
    private Message ownedMessage(long owner,String id){
        return db.sql("SELECT m.* FROM ai_message m JOIN ai_room r ON r.id=m.room WHERE m.id=? AND r.owner=?")
                .params(id,owner).query(Message.class).optional().orElseThrow(Assistant::missing);
    }
    List<Reference> references(long owner,String id)throws Exception{
        var m=ownedMessage(owner,id);
        if(m.sources()==null)return List.of();
        var sources=json.readTree(m.sources());
        List<Reference> refs=new ArrayList<>();
        for(String domain:List.of("docs","chat")){
            var items=sources.path(domain);
            for(int i=0;i<items.size();i++){
                var item=items.get(i);
                String label=domain.equals("docs")?"文档 · 第 "+item.path("page").asInt()+" 页 · 段 "+item.path("position").asInt()
                        :"消息 · #"+item.path("seq").asLong();
                refs.add(new Reference(domain,i,label));
            }
        }
        if(sources.path("schedule").isObject())refs.add(new Reference("schedule",0,"查看该周课表"));
        if(sources.path("availability").isObject())refs.add(new Reference("availability",0,"查看当前授权下的共同空档"));
        return refs;
    }
    Evidence resolve(long owner,String id,String domain,int index)throws Exception{
        var message=ownedMessage(owner,id);
        if(message.sources()==null)throw missing();
        var stored=json.readTree(message.sources()).path(domain);
        if(stored.isMissingNode() || index<0)throw missing();
        if(domain.equals("docs")||domain.equals("chat")){
            if(!stored.isArray()||index>=stored.size())throw missing();
            var item=stored.get(index);
            if(domain.equals("docs")){
                var segment=kb.citation(owner,item.path("doc").asText(),item.path("version").asLong(),item.path("position").asInt());
                return new Evidence("第 "+segment.page()+" 页 · 段 "+segment.position(),List.of(segment.text()));
            }
            var rows=search.context(owner,item.path("source").asText(),item.path("scope").asText(),item.path("seq").asLong());
            if(rows.stream().noneMatch(r->r.seq()==item.path("seq").asLong()))throw missing();
            return new Evidence("消息上下文",rows.stream().map(r->"#"+r.seq()+" · "+r.sender()+" · "+r.time()+" "+r.text()).toList());
        }
        if(index!=0)throw missing();
        var selected=db.sql("SELECT selected FROM ai_run WHERE owner=? AND answer=?").params(owner,id).query(String.class).optional().orElseThrow(Assistant::missing);
        var input=json.readValue(selected,Start.class);
        if(domain.equals("schedule")&&input.termId()!=null){
            var w=schedule.week(owner,input.termId(),LocalDate.parse(stored.path("monday").asText()));
            return new Evidence(w.term().name()+" · "+w.monday(),w.lessons().stream().map(l->l.date()+" "+l.startTime()+"–"+l.endTime()+" "+l.course()+" "+l.location()).toList());
        }
        if(domain.equals("availability")&&input.availability()!=null){
            var m=input.availability();
            var match=sharing.match(owner,m);
            if(!match.covered())return new Evidence("覆盖不足",List.of("缺失成员 "+match.missing()));
            var zone=java.time.ZoneId.of(m.zone());
            return new Evidence("共同空档 · "+zone,match.free().isEmpty()?List.of("当前窗口内无共同空档"):
                    match.free().stream().map(g->g.start().atZone(zone).toLocalDateTime()+" – "+g.end().atZone(zone).toLocalTime()).toList());
        }
        throw missing();
    }
    private AgentGateway.File image(String auth,String fileId){
        var f=gateway.file(auth,fileId);
        if(!f.type().startsWith("image/"))throw bad("附件需要图片");
        return f;
    }
    String start(long owner,String auth,Start s){
        if(s.text()==null||s.text().isBlank()||s.text().length()>12000)throw bad("问题为空或过长");
        if(s.image()!=null)image(auth,s.image());
        String run=id(),question=id();
        String room=tx.execute(status->{
            var b=get(owner,s.branch(),true);
            if(b.running()!=null)throw new ResponseStatusException(HttpStatus.CONFLICT,"分支正在生成回答");
            db.sql("INSERT INTO ai_usage VALUES(?,CURRENT_DATE,1) ON DUPLICATE KEY UPDATE runs=runs+1").param(owner).update();
            if(db.sql("SELECT runs FROM ai_usage WHERE owner=? AND day=CURRENT_DATE").param(owner).query(Integer.class).single()>quota)
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"今日用量已达上限");
            db.sql("INSERT INTO ai_message(id,room,parent,role,content,attachment) VALUES(?,?,?,'user',?,?)")
                    .params(Arrays.asList(question,b.room(),b.head(),s.text(),s.image())).update();
            db.sql("INSERT INTO ai_run(id,branch,owner,state,selected,question) VALUES(?,?,?,'running',?,?)")
                    .params(run,s.branch(),owner,encode(s),question).update();
            db.sql("UPDATE ai_branch SET head=?,running=? WHERE id=?").params(question,run,s.branch()).update();
            return b.room();
        });
        try{workers.execute(()->execute(owner,auth,room,question,run,s));}
        catch(RejectedExecutionException e){fail(run,"助手繁忙，请稍后重试");}
        return run;
    }
    private void execute(long owner,String auth,String room,String question,String run,Start s){
        try{
            Map<String,Object> sources=new LinkedHashMap<>();
            Map<String,Boolean> tools=new HashMap<>();
            if(s.availability()!=null)tools.put("availability",true);
            if(s.termId()!=null)tools.put("schedule",true);
            if(s.chat()!=null)tools.put("chat",true);
            if(s.documents()!=null&&!s.documents().isEmpty())tools.put("docs",true);
            List<Object> turns=new ArrayList<>();
            for(var m:chain(room,question)){
                Object content=m.content();
                if(m.attachment()!=null){
                    var file=image(auth,m.attachment());
                    content=List.of(Map.of("type","text","text",m.content()),Map.of("type","image_url","image_url",
                            Map.of("url","data:"+file.type()+";base64,"+Base64.getEncoder().encodeToString(file.bytes()))));
                }
                turns.add(Map.of("role",m.role(),"content",content));
            }
            StringBuilder answer=new StringBuilder();
            String checkpoint=gateway.agent.post().uri("/runs").body(Map.of("runId",run,"messages",turns,"sources",tools,"remoteTools",true))
                    .exchange((request,response)->{
                        if(!response.getStatusCode().is2xxSuccessful())throw new IOException("推理服务出错");
                        try(var reader=new BufferedReader(new InputStreamReader(response.getBody(),StandardCharsets.UTF_8))){
                            String line;
                            while((line=reader.readLine())!=null){
                                var node=json.readTree(line);
                                String type=node.path("type").asText();
                                if(type.equals("evidence")){
                                    node.path("sources").fields().forEachRemaining(field->sources.put(field.getKey(),field.getValue()));
                                    continue;
                                }
                                if(type.equals("complete"))return node.path("checkpoint").asText();
                                if(type.equals("delta"))answer.append(node.path("text").asText());
                                event(run,type,line);
                            }
                        }
                        throw new IOException("推理流提前结束");
                    });
            tx.executeWithoutResult(status->{
                var b=get(owner,s.branch(),true);
                if(!run.equals(b.running()))return;
                String message=id();
                db.sql("INSERT INTO ai_message(id,room,parent,role,content,checkpoint,sources) VALUES(?,?,?,'assistant',?,?,?)")
                        .params(message,room,question,answer.toString(),checkpoint,encode(sources)).update();
                db.sql("UPDATE ai_branch SET head=?,running=NULL WHERE id=?").params(message,s.branch()).update();
                db.sql("UPDATE ai_run SET state='complete',answer=? WHERE id=?").params(message,run).update();
                event(run,"complete",encode(Map.of("message",message)));
            });
        }catch(Exception e){fail(run,"推理失败："+e.getClass().getSimpleName());}
    }
    Object tool(String run,String domain)throws Exception{
        record Scope(long owner,String selected){}
        var scope=db.sql("SELECT owner,selected FROM ai_run WHERE id=? AND state='running'").param(run)
                .query(Scope.class).optional().orElseThrow(Assistant::missing);
        var s=json.readValue(scope.selected(),Start.class);
        long owner=scope.owner();
        return switch(domain){
            case "availability" -> {if(s.availability()==null)throw missing();yield sharing.match(owner,s.availability());}
            case "schedule" -> {if(s.termId()==null)throw missing();yield schedule.week(owner,s.termId(),s.weekOf());}
            case "chat" -> {if(s.chat()==null)throw missing();yield search.search(owner,s.chat()).stream().limit(5).toList();}
            case "docs" -> {if(s.documents()==null)throw missing();yield kb.find(owner,new Knowledge.Find(s.text(),s.documents(),s.hyde(),s.graph()));}
            default -> throw missing();
        };
    }
    private void event(String run,String type,String data){
        tx.executeWithoutResult(status->{
            db.sql("SELECT id FROM ai_run WHERE id=? FOR UPDATE").param(run).query(String.class).single();
            long seq=db.sql("SELECT COALESCE(MAX(seq),0)+1 FROM ai_event WHERE run_id=?").param(run).query(Long.class).single();
            db.sql("INSERT INTO ai_event(run_id,seq,type,body) VALUES(?,?,?,?)").params(run,seq,type,data).update();
            db.sql("UPDATE ai_run SET updated=CURRENT_TIMESTAMP WHERE id=?").param(run).update();
        });
    }
    private void fail(String run,String reason){
        tx.executeWithoutResult(status->{
            if(db.sql("UPDATE ai_run SET state='failed',error=? WHERE id=? AND state='running'").params(reason,run).update()==0)return;
            db.sql("UPDATE ai_branch SET running=NULL WHERE running=?").param(run).update();
            event(run,"failed",encode(Map.of("reason",reason)));
        });
    }
    @Scheduled(fixedDelay=60000)
    void expire(){
        db.sql("SELECT id FROM ai_run WHERE state='running' AND updated<CURRENT_TIMESTAMP-INTERVAL 15 MINUTE")
                .query(String.class).list().forEach(id->fail(id,"执行中断"));
        db.sql("DELETE e FROM ai_event e JOIN ai_run r ON r.id=e.run_id WHERE r.state<>'running' AND r.updated<CURRENT_TIMESTAMP-INTERVAL 7 DAY").update();
    }
    Run run(long owner,String run){return db.sql("SELECT id,branch,state,answer,error FROM ai_run WHERE id=? AND owner=?").params(run,owner).query(Run.class).optional().orElseThrow(Assistant::missing);}
    List<Event> events(String run,long after){return db.sql("SELECT seq,type,body,CAST(created AS CHAR) AS time FROM ai_event WHERE run_id=? AND seq>? ORDER BY seq LIMIT 100")
            .params(run,after).query(Event.class).list();}
    @PreDestroy void shutdown(){workers.shutdownNow();}
}
