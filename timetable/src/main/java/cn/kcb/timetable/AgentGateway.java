package cn.kcb.timetable;

import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
@Profile("mysql")
public class AgentGateway {
    final RestClient agent;
    final RestClient identity;
    public AgentGateway(@Value("${kcb.agent-url:http://localhost:8090}")String agentUrl,
                        @Value("${KCB_AGENT_KEY:}")String key,@Value("${kcb.identity-url:http://localhost:8081}")String identityUrl){
        var factory=new SimpleClientHttpRequestFactory();factory.setConnectTimeout(2000);factory.setReadTimeout(330000);
        agent=RestClient.builder().baseUrl(agentUrl).requestFactory(factory).defaultHeader("X-Agent-Key",key).build();
        var files=new SimpleClientHttpRequestFactory();files.setConnectTimeout(2000);files.setReadTimeout(10000);
        identity=RestClient.builder().baseUrl(identityUrl).requestFactory(files).build();
    }
    record File(byte[] bytes,String type,String name){}
    File file(String auth,String id){
        var response=identity.get().uri("/api/files/{id}",id).header("Authorization",auth).retrieve().toEntity(byte[].class);
        return new File(Objects.requireNonNull(response.getBody()),String.valueOf(response.getHeaders().getContentType()),
                response.getHeaders().getContentDisposition().getFilename());
    }
}
