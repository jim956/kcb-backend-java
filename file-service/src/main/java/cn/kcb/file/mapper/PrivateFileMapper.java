package cn.kcb.file.mapper;

import cn.kcb.file.entity.PrivateFile;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface PrivateFileMapper extends BaseMapper<PrivateFile> {
    default PrivateFile find(long owner, String id) {
        return selectOne(new LambdaQueryWrapper<PrivateFile>()
                .eq(PrivateFile::getOwner, owner)
                .eq(PrivateFile::getId, id));
    }

    default List<PrivateFile> listByOwner(long owner) {
        return selectList(new LambdaQueryWrapper<PrivateFile>()
                .eq(PrivateFile::getOwner, owner)
                .orderByDesc(PrivateFile::getCreatedAt)
                .orderByAsc(PrivateFile::getId));
    }

    default List<Map<String, Object>> page(Long owner, String purpose, String query,
                                           int offset, int limit) {
        return selectMaps(adminQuery(owner, purpose, query)
                .select("id", "owner", "purpose", "name", "bytes", "media_type", "created_at")
                .orderByDesc("created_at")
                .orderByAsc("id")
                .last("LIMIT " + limit + " OFFSET " + offset));
    }

    default List<Map<String, Object>> exportRows(Long owner, String purpose, String query) {
        return selectMaps(adminQuery(owner, purpose, query)
                .select("id", "owner", "purpose", "name", "bytes", "media_type", "created_at")
                .orderByAsc("id")
                .last("LIMIT 10000"));
    }

    private QueryWrapper<PrivateFile> adminQuery(Long owner, String purpose, String query) {
        String keyword = query == null ? "" : query.strip();
        return new QueryWrapper<PrivateFile>()
                .eq(owner != null, "owner", owner)
                .eq(purpose != null && !purpose.isBlank(), "purpose", purpose)
                .like(!keyword.isEmpty(), "name", keyword);
    }

    default PrivateFile findAny(String id) {
        return selectById(id);
    }

    default List<Map<String, Object>> stats(Long owner) {
        return selectMaps(new QueryWrapper<PrivateFile>()
                .select("purpose", "COUNT(*) AS files", "COALESCE(SUM(bytes),0) AS bytes")
                .eq(owner != null, "owner", owner)
                .groupBy("purpose")
                .orderByAsc("purpose"));
    }
}