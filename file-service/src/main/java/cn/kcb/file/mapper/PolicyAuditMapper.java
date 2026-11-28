package cn.kcb.file.mapper;

import cn.kcb.file.entity.PolicyAudit;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface PolicyAuditMapper extends BaseMapper<PolicyAudit> {
    @Select("SELECT * FROM policy_audit ORDER BY id DESC LIMIT 100 OFFSET #{offset}")
    List<Map<String, Object>> page(@Param("offset") int offset);
}