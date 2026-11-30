package cn.kcb.auth.mapper;

import cn.kcb.auth.entity.LoginAudit;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface LoginAuditMapper extends BaseMapper<LoginAudit> {
    default void audit(String login, String source, String result) {
        LoginAudit audit = new LoginAudit();
        audit.setLogin(login);
        audit.setSource(source);
        audit.setResult(result);
        insert(audit);
    }

    default List<Map<String, Object>> page(int offset) {
        return selectMaps(new QueryWrapper<LoginAudit>()
                .select("id", "login", "source", "result", "created_at")
                .orderByDesc("id")
                .last("LIMIT 100 OFFSET " + offset));
    }

    default List<Map<String, Object>> exportAll() {
        return selectMaps(new QueryWrapper<LoginAudit>()
                .select("id", "login", "source", "result", "created_at")
                .orderByAsc("id"));
    }
}