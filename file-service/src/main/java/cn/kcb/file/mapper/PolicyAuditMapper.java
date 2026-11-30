package cn.kcb.file.mapper;

import cn.kcb.file.entity.PolicyAudit;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface PolicyAuditMapper extends BaseMapper<PolicyAudit> {
    default List<Map<String, Object>> page(int offset) {
        return selectMaps(new QueryWrapper<PolicyAudit>()
                .orderByDesc("id")
                .last("LIMIT 100 OFFSET " + offset));
    }

    default List<Map<String, Object>> exportAll() {
        return selectMaps(new QueryWrapper<PolicyAudit>()
                .select("id", "operator_id", "purpose", "old_value", "new_value", "created_at")
                .orderByAsc("id")
                .last("LIMIT 10000"));
    }
}