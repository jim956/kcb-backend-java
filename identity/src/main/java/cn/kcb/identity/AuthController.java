package cn.kcb.identity;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class AuthController {
    record Login(String login,String password) {}
    record Refresh(String refreshToken) {}
    record Profile(long id,String login,String displayName,boolean administrator) {}
    private final Sessions sessions;
    private final Accounts accounts;
    public AuthController(Sessions sessions, Accounts accounts) {
        this.sessions=sessions;
        this.accounts=accounts;
    }
    @PostMapping("/auth/login")
    Sessions.Tokens login(@RequestBody Login body,HttpServletRequest request) {
        return sessions.login(body.login(),body.password(),request.getRemoteAddr());
    }
    @PostMapping("/auth/refresh")
    Sessions.Tokens refresh(@RequestBody Refresh body) { return sessions.refresh(body.refreshToken()); }
    @PostMapping("/auth/logout")
    void logout(@RequestBody Refresh body) { sessions.logout(body.refreshToken()); }
    @GetMapping("/me")
    Profile me(@RequestHeader(value="Authorization",required=false) String auth) {
        var account=accounts.byId(sessions.owner(auth));
        return new Profile(account.id(),account.login(),account.displayName(),accounts.admin(account.id()));
    }
}
