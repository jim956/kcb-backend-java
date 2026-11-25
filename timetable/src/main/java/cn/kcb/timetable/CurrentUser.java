package cn.kcb.timetable;

import cn.kcb.platform.Platform;
import com.fasterxml.jackson.databind.ObjectMapper;
import feign.*;
import java.net.URI;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class CurrentUser {
    record Profile(long id,boolean administrator){}
    interface Identity {
        @RequestLine("GET /api/me")
        @Headers("Authorization: {token}")
        Profile me(URI origin,@Param("token")String authorization);
    }
    private final Platform platform;
    private final Identity identity;
    private final String url;
    public CurrentUser(Platform platform,ObjectMapper json,@Value("${kcb.identity-url:http://localhost:8081}")String url){
        this.platform=platform;this.url=url;
        this.identity=Feign.builder().retryer(Retryer.NEVER_RETRY)
                .options(new Request.Options(2,TimeUnit.SECONDS,3,TimeUnit.SECONDS,false))
                .decoder((response,type)->json.readValue(response.body().asInputStream(),Profile.class)).target(Identity.class,url);
    }
    long id(String auth){return profile(auth).id();}
    long admin(String auth){var p=profile(auth);if(!p.administrator())throw new ResponseStatusException(HttpStatus.FORBIDDEN);return p.id();}
    private Profile profile(String auth){
        try{return identity.me(platform.service("kcb-identity",url),auth);}
        catch(FeignException e){
            throw new ResponseStatusException(e.status()==401?HttpStatus.UNAUTHORIZED:HttpStatus.SERVICE_UNAVAILABLE,"身份服务请求失败");
        }
    }
}
