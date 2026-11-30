package cn.kcb.auth.mapper;

import cn.kcb.auth.entity.AdminAuditEntity;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface AdminAuditMapper extends BaseMapper<AdminAuditEntity> {
    default void audit(long operator, String action, String target, String detail) {
        AdminAuditEntity row = new AdminAuditEntity();
        row.setOperatorId(operator);
        row.setAction(action);
        row.setTarget(target == null ? "" : target);
        row.setDetail(detail);
        insert(row);
    }

    default List<Map<String, Object>> page(int offset, int limit) {
        return selectMaps(new QueryWrapper<AdminAuditEntity>()
                .select("id", "operator_id", "action", "target", "detail", "created_at")
                .orderByDesc("id")
                .last("LIMIT " + limit + " OFFSET " + offset));
    }

    default List<Map<String, Object>> exportAll() {
        return selectMaps(new QueryWrapper<AdminAuditEntity>()
                .select("id", "operator_id", "action", "target", "detail", "created_at")
                .orderByAsc("id"));
    }
}