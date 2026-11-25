package cn.kcb.timetable;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

@Service
@Profile("mysql")
public class Imports {
    record Job(String id,long owner,long termId,String fileId,String format,String state,long version,long baseVersion,
               String error,String confirmKey,int inserted,String draft) {}
    record Preview(String id,long termId,String fileId,String format,String state,long version,long baseVersion,
                   long timetableVersion,String error,int inserted,List<ImportParser.Row> rows,List<Integer> conflictRows) {}
    record Create(String fileId,long termId,String format) {}
    record Confirm(long version,long timetableVersion,String key) {}
    record Edit(long version,List<ImportParser.Row> rows) {}
    private final JdbcClient db;
    private final Schedule schedule;
    private final ImportParser parser;
    private final ObjectMapper json;
    private final RestClient identity;

    public Imports(JdbcClient db,Schedule schedule,ImportParser parser,ObjectMapper json,
                   @Value("${kcb.identity-url:http://localhost:8081}") String identityUrl) {
        this.db=db;this.schedule=schedule;this.parser=parser;this.json=json;
        var factory=new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(2000);factory.setReadTimeout(15000);
        identity=RestClient.builder().requestFactory(factory).baseUrl(identityUrl).build();
    }
    private static ResponseStatusException bad(String reason) { return new ResponseStatusException(HttpStatus.BAD_REQUEST,reason); }
    private static ResponseStatusException conflict() {return new ResponseStatusException(HttpStatus.CONFLICT,"草稿或课表版本已变化");}
    String create(long owner,String auth,Create c) {
        var term=schedule.term(owner,c.termId(),false);
        if(!Set.of("xlsx","grid","ocr").contains(c.format())) throw bad("未知模板");
        var remote=identity.get().uri("/api/files/{id}",c.fileId()).header("Authorization",auth)
                .retrieve().onStatus(HttpStatusCode::is4xxClientError,(req,res)->{
                    throw new ResponseStatusException(HttpStatus.NOT_FOUND,"无法读取该文件");
                }).toEntity(byte[].class);
        String mime=String.valueOf(remote.getHeaders().getContentType());
        if(c.format().equals("ocr")?!mime.startsWith("image/"):!mime.contains("spreadsheetml.sheet")) throw bad("格式与文件不符");
        String id=UUID.randomUUID().toString();
        db.sql("INSERT INTO timetable_import(id,owner,term_id,file_id,format,payload,base_version) VALUES(?,?,?,?,?,?,?)")
                .params(id,owner,c.termId(),c.fileId(),c.format(),remote.getBody(),term.version()).update();
        return id;
    }
    private Job get(long owner,String id,boolean lock) {
        return db.sql("""
                SELECT id,owner,term_id,file_id,format,state,version,base_version,error,confirm_key,inserted,draft
                FROM timetable_import WHERE id=? AND owner=?
                """+(lock?" FOR UPDATE":"")).params(id,owner).query(Job.class).optional()
                .orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
    private List<ImportParser.Row> rows(Job j) {
        if(j.draft()==null) return List.of();
        try{return json.readValue(j.draft(),new TypeReference<>(){});}
        catch(Exception e){throw new IllegalStateException(e);}
    }
    private String encode(List<ImportParser.Row> rows) {
        try{return json.writeValueAsString(rows);}catch(Exception e){throw new IllegalStateException(e);}
    }
    List<ImportParser.Row> validate(Schedule.Term t,List<ImportParser.Row> rows) {
        int count=schedule.slots(t.id()).size();
        if(rows==null || rows.size()>4000) throw bad("草稿行数超限");
        var result=new ArrayList<ImportParser.Row>();
        for(var row:rows) {
            if(row==null) throw bad("空草稿行");
            String error="";
            if(!row.excluded()) try {
                schedule.checkRule(t,ImportParser.rule(row,t.weeks()),count);
            } catch(ResponseStatusException e){error=e.getReason();}
              catch(RuntimeException e){error="请核对星期、开始节、结束节及周次";}
            result.add(new ImportParser.Row(row.source(),row.course(),row.weekday(),row.first(),row.last(),row.weeks(),
                    row.location(),row.excluded(),row.evidence(),error));
        }
        return result;
    }

    @Transactional
    public void parse(String id) throws Exception {
        record Input(long owner,long termId,String format,byte[] payload) {}
        var input=db.sql("SELECT owner,term_id,format,payload FROM timetable_import WHERE id=? AND state='queued' FOR UPDATE")
                .param(id).query(Input.class).optional();
        if(input.isEmpty()) return;
        var i=input.get();
        var parsed=parser.parse(i.payload(),i.format());
        if(parsed.isEmpty()) throw bad("未能提取课程行，请核对文件与模板");
        var checked=validate(schedule.term(i.owner(),i.termId(),false),parsed);
        db.sql("UPDATE timetable_import SET state='draft',draft=?,version=version+1,error=NULL WHERE id=?")
                .params(encode(checked),id).update();
    }
    @Transactional(readOnly=true)
    public Preview preview(long owner,String id){
        var j=get(owner,id,false);
        var term=schedule.term(owner,j.termId(),false);
        var rows=rows(j);
        List<Integer> conflicts=new ArrayList<>();
        if(j.baseVersion()!=term.version() && j.state().equals("draft")){
            var rules=schedule.rules(term.id());
            for(var r:rows) if(!r.excluded() && r.error().isEmpty()){
                var rule=ImportParser.rule(r,term.weeks());
                if(rules.stream().anyMatch(old->old.weekday()==rule.weekday() && old.firstSlot()<=rule.lastSlot()
                        && old.lastSlot()>=rule.firstSlot() && !Collections.disjoint(old.weeks(),rule.weeks()))) conflicts.add(r.source());
            }
        }
        return new Preview(id,j.termId(),j.fileId(),j.format(),j.state(),j.version(),j.baseVersion(),term.version(),j.error(),j.inserted(),rows,conflicts);
    }
    @Transactional
    public void edit(long owner,String id,Edit edit){
        var j=get(owner,id,true);
        if(!j.state().equals("draft")||j.version()!=edit.version()) throw conflict();
        var checked=validate(schedule.term(owner,j.termId(),false),edit.rows());
        db.sql("UPDATE timetable_import SET draft=?,version=version+1 WHERE id=?").params(encode(checked),id).update();
    }
    @Transactional
    public Preview confirm(long owner,String id,Confirm c) {
        if(c.key()==null || c.key().isBlank() || c.key().length()>80) throw bad("确认键无效");
        var j=get(owner,id,true);
        if(j.state().equals("confirmed") && c.key().equals(j.confirmKey())) return preview(owner,id);
        if(!j.state().equals("draft") || j.version()!=c.version()) throw conflict();
        var term=schedule.editing(owner,j.termId(),c.timetableVersion());
        var rows=validate(term,rows(j));
        int count=0,slots=schedule.slots(term.id()).size();
        for(var r:rows) if(!r.excluded()){
            if(!r.error().isBlank()) throw bad("请核对原行 "+r.source());
            schedule.writeRule(term,ImportParser.rule(r,term.weeks()),slots);
            count++;
        }
        if(count==0) throw bad("请至少选择一行");
        schedule.bump(term.id());
        db.sql("UPDATE timetable_import SET state='confirmed',confirm_key=?,inserted=?,payload=NULL,version=version+1 WHERE id=?")
                .params(c.key(),count,id).update();
        return preview(owner,id);
    }
    @Transactional
    public void transition(long owner,String id,boolean cancel){
        var j=get(owner,id,true);
        if(cancel && !j.state().equals("confirmed")){
            db.sql("UPDATE timetable_import SET state='cancelled',payload=NULL,version=version+1 WHERE id=?").param(id).update();
        }else if(!cancel && j.state().equals("failed")){
            db.sql("UPDATE timetable_import SET state='queued',dispatched=NULL,error=NULL,version=version+1 WHERE id=?").param(id).update();
        }else throw conflict();
    }
    List<String> history(long owner){
        return db.sql("SELECT id FROM timetable_import WHERE owner=? ORDER BY id").param(owner).query(String.class).list();
    }
}
