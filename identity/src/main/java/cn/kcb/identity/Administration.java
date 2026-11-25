package cn.kcb.identity;

import java.util.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.CommandLineRunner;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/admin")
public class Administration implements CommandLineRunner {
    record Update(long maxBytes,long version){}
    private final JdbcClient db;
    private final Accounts accounts;
    private final Sessions sessions;
    private final ObjectMapper json;
    private final BCryptPasswordEncoder encoder;
    private final String bootstrap;
    public Administration(JdbcClient db,Accounts accounts,Sessions sessions,ObjectMapper json,
                          BCryptPasswordEncoder encoder,@Value("${KCB_ADMIN_PASSWORD:}")String bootstrap){
        this.db=db;this.accounts=accounts;this.sessions=sessions;this.json=json;this.encoder=encoder;this.bootstrap=bootstrap;
    }
    public void run(String... args){
        if(!bootstrap.isBlank())db.sql("INSERT INTO account(login,display_name,password_hash,administrator) VALUES('admin','管理员',?,TRUE) ON DUPLICATE KEY UPDATE login=VALUES(login)")
                .param(encoder.encode(bootstrap)).update();
    }
    private long admin(String auth){long owner=sessions.owner(auth);if(!accounts.admin(owner))throw new ResponseStatusException(HttpStatus.FORBIDDEN);return owner;}
    @GetMapping("/policies") List<Map<String,Object>> policies(@RequestHeader("Authorization")String auth){admin(auth);return db.sql("SELECT * FROM upload_policy ORDER BY purpose").query().listOfRows();}
    @PutMapping("/policies/{purpose}")
    @Transactional
    public void update(@RequestHeader("Authorization")String auth,@PathVariable String purpose,@RequestBody Update body)throws Exception{
        long owner=admin(auth);
        if(body.maxBytes()<1||body.maxBytes()>67108864)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"限额需在 1–67108864 字节内");
        var before=db.sql("SELECT * FROM upload_policy WHERE purpose=? FOR UPDATE").param(purpose).query().listOfRows();
        if(before.isEmpty())throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        if(db.sql("UPDATE upload_policy SET max_bytes=?,version=version+1 WHERE purpose=? AND version=?")
                .params(body.maxBytes(),purpose,body.version()).update()!=1)throw new ResponseStatusException(HttpStatus.CONFLICT);
        var after=db.sql("SELECT * FROM upload_policy WHERE purpose=?").param(purpose).query().singleRow();
        db.sql("INSERT INTO policy_audit(operator_id,purpose,old_value,new_value) VALUES(?,?,?,?)")
                .params(owner,purpose,json.writeValueAsString(before.get(0)),json.writeValueAsString(after)).update();
    }
    @GetMapping("/policy-audit") List<Map<String,Object>> audit(@RequestHeader("Authorization")String auth,
        @RequestParam(defaultValue="0")int offset){admin(auth);return db.sql("SELECT * FROM policy_audit ORDER BY id DESC LIMIT 100 OFFSET ?").param(Math.max(0,offset)).query().listOfRows();}
    @GetMapping("/login-audit") List<Map<String,Object>> risk(@RequestHeader("Authorization")String auth,
        @RequestParam(defaultValue="0")int offset){admin(auth);return db.sql("SELECT * FROM login_audit ORDER BY id DESC LIMIT 100 OFFSET ?").param(Math.max(0,offset)).query().listOfRows();}
}
