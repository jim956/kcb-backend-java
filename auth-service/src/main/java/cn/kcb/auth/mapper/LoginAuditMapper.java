package cn.kcb.auth.mapper;

import cn.kcb.auth.entity.LoginAudit;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface LoginAuditMapper extends BaseMapper<LoginAudit> {
    @Insert("INSERT INTO login_audit(login,source,result) VALUES(#{login},#{source},#{result})")
    void audit(@Param("login") String login, @Param("source") String source, @Param("result") String result);

    @Select("SELECT id,login,source,result,created_at FROM login_audit ORDER BY id DESC LIMIT 100 OFFSET #{offset}")
    List<Map<String, Object>> page(@Param("offset") int offset);
}