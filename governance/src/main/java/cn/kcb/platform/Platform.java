package cn.kcb.platform;

import com.alibaba.csp.sentinel.*;
import com.alibaba.csp.sentinel.slots.block.*;
import com.alibaba.csp.sentinel.slots.block.flow.*;
import com.alibaba.nacos.api.*;
import com.alibaba.nacos.api.config.ConfigService;
import com.alibaba.nacos.api.config.listener.Listener;
import com.alibaba.nacos.api.naming.NamingService;
import jakarta.annotation.PreDestroy;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.Executor;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.web.filter.OncePerRequestFilter;

@AutoConfiguration
public class Platform implements org.springframework.web.servlet.config.annotation.WebMvcConfigurer {
    private final Environment env;
    private NamingService naming;
    private ConfigService config;
    private String address,name;
    private int port;
    public Platform(Environment env){this.env=env;}
    public String[] origins(){
        return Arrays.stream(env.getProperty("KCB_ALLOWED_ORIGINS","http://localhost:[*],http://127.0.0.1:[*]").split(","))
                .map(String::strip).filter(value->!value.isEmpty()).toArray(String[]::new);
    }
    @Override public void addCorsMappings(org.springframework.web.servlet.config.annotation.CorsRegistry registry){
        registry.addMapping("/api/**").allowedOriginPatterns(origins())
                .allowedMethods("GET","POST","PUT","DELETE","OPTIONS").exposedHeaders("Retry-After");
    }
    private void limits(String data){
        Properties p=new Properties();
        try{if(data!=null)p.load(new StringReader(data));}catch(IOException e){throw new IllegalArgumentException(e);}
        List<FlowRule> rules=new ArrayList<>();
        for(String resource:List.of("login","import","assistant")){
            String key="kcb.limit."+resource;
            var rule=new FlowRule(resource);
            rule.setGrade(RuleConstant.FLOW_GRADE_QPS);
            rule.setCount(Double.parseDouble(p.getProperty(key,env.getProperty(key,"20"))));
            rules.add(rule);
        }
        FlowRuleManager.loadRules(rules);
    }
    @EventListener(ApplicationReadyEvent.class)
    public void register()throws Exception{
        limits(null);
        String server=env.getProperty("KCB_NACOS_ADDR","");
        if(server.isBlank())return;
        Properties p=new Properties();p.put("serverAddr",server);
        for(String option:List.of("username","password","namespace"))p.put(option,env.getProperty("KCB_NACOS_"+option.toUpperCase(Locale.ROOT),""));
        name=env.getRequiredProperty("spring.application.name");port=env.getProperty("local.server.port",Integer.class,8080);
        address=env.getProperty("KCB_ADVERTISE_HOST",InetAddress.getLocalHost().getHostAddress());
        naming=NacosFactory.createNamingService(p);
        naming.registerInstance(name,address,port);
        config=NacosFactory.createConfigService(p);
        String file=name+".properties";
        limits(config.getConfigAndSignListener(file,"DEFAULT_GROUP",3000,new Listener(){
            public Executor getExecutor(){return null;}
            public void receiveConfigInfo(String data){limits(data);}
        }));
    }
    public URI service(String name,String fallback){
        if(naming!=null)try{
            var instance=naming.selectOneHealthyInstance(name);
            return new URI("http",null,instance.getIp(),instance.getPort(),null,null,null);
        }catch(Exception ignored){}
        return URI.create(fallback);
    }
    @PreDestroy void close()throws Exception{
        if(naming!=null){naming.deregisterInstance(name,address,port);naming.shutDown();}
        if(config!=null)config.shutDown();
    }
    @Bean OncePerRequestFilter entryLimits(){
        return new OncePerRequestFilter(){
            @Override protected void doFilterInternal(HttpServletRequest req,HttpServletResponse res,FilterChain chain)throws IOException,ServletException{
                String path=req.getRequestURI(),resource=null;
                if("POST".equals(req.getMethod()))resource=switch(path){
                    case "/api/auth/login" -> "login";
                    case "/api/timetable-imports" -> "import";
                    case "/api/ai/runs" -> "assistant";
                    default -> null;
                };
                if(resource==null){chain.doFilter(req,res);return;}
                try(Entry entry=SphU.entry(resource)){chain.doFilter(req,res);}
                catch(BlockException e){res.setHeader("Retry-After","1");res.sendError(429,"请求过于频繁");}
            }
        };
    }
}
