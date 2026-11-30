package cn.kcb.knowledge.mapper;

import cn.kcb.knowledge.entity.KnowledgeDocEntity;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface KnowledgeDocMapper extends BaseMapper<KnowledgeDocEntity> {
    default List<KnowledgeDocEntity> listByOwner(long owner) {
        return selectList(new LambdaQueryWrapper<KnowledgeDocEntity>()
                .eq(KnowledgeDocEntity::getOwner, owner)
                .ne(KnowledgeDocEntity::getState, "deleted")
                .orderByAsc(KnowledgeDocEntity::getName));
    }

    default KnowledgeDocEntity find(long owner, String id) {
        return selectOne(new LambdaQueryWrapper<KnowledgeDocEntity>()
                .eq(KnowledgeDocEntity::getOwner, owner)
                .eq(KnowledgeDocEntity::getId, id)
                .ne(KnowledgeDocEntity::getState, "deleted"));
    }

    default KnowledgeDocEntity snapshot(String id) {
        return selectById(id);
    }

    default KnowledgeDocEntity snapshotForUpdate(String id) {
        return selectOne(new LambdaQueryWrapper<KnowledgeDocEntity>()
                .eq(KnowledgeDocEntity::getId, id)
                .last("FOR UPDATE"));
    }

    default KnowledgeDocEntity work() {
        LocalDateTime stale = LocalDateTime.now().minusMinutes(15);
        return selectOne(new LambdaQueryWrapper<KnowledgeDocEntity>()
                .and(w -> w.eq(KnowledgeDocEntity::getState, "queued")
                        .or(x -> x.in(KnowledgeDocEntity::getState, "parsing", "indexing")
                                .lt(KnowledgeDocEntity::getClaimed, stale)))
                .last("LIMIT 1 FOR UPDATE SKIP LOCKED"));
    }

    default void claim(String id) {
        update(null, new LambdaUpdateWrapper<KnowledgeDocEntity>()
                .eq(KnowledgeDocEntity::getId, id)
                .set(KnowledgeDocEntity::getState, "parsing")
                .set(KnowledgeDocEntity::getClaimed, LocalDateTime.now()));
    }

    default int indexing(String id, long version) {
        return update(null, new LambdaUpdateWrapper<KnowledgeDocEntity>()
                .eq(KnowledgeDocEntity::getId, id)
                .eq(KnowledgeDocEntity::getVersion, version)
                .set(KnowledgeDocEntity::getState, "indexing"));
    }

    default int ready(String id, long version) {
        return update(null, new LambdaUpdateWrapper<KnowledgeDocEntity>()
                .eq(KnowledgeDocEntity::getId, id)
                .eq(KnowledgeDocEntity::getVersion, version)
                .eq(KnowledgeDocEntity::getState, "indexing")
                .set(KnowledgeDocEntity::getState, "ready")
                .set(KnowledgeDocEntity::getPayload, null));
    }

    default void failed(String id, long version, String error) {
        update(null, new LambdaUpdateWrapper<KnowledgeDocEntity>()
                .eq(KnowledgeDocEntity::getId, id)
                .eq(KnowledgeDocEntity::getVersion, version)
                .set(KnowledgeDocEntity::getState, "failed")
                .set(KnowledgeDocEntity::getError, error));
    }

    default int delete(long owner, String id) {
        return update(null, new LambdaUpdateWrapper<KnowledgeDocEntity>()
                .eq(KnowledgeDocEntity::getOwner, owner)
                .eq(KnowledgeDocEntity::getId, id)
                .ne(KnowledgeDocEntity::getState, "deleted")
                .setIncrBy(KnowledgeDocEntity::getVersion, 1)
                .set(KnowledgeDocEntity::getState, "deleted")
                .set(KnowledgeDocEntity::getPayload, null));
    }

    default Long version(String id) {
        KnowledgeDocEntity document = selectOne(new LambdaQueryWrapper<KnowledgeDocEntity>()
                .select(KnowledgeDocEntity::getVersion)
                .eq(KnowledgeDocEntity::getId, id));
        return document == null ? null : document.getVersion();
    }

    default List<KnowledgeDocEntity> projectionSources() {
        return selectList(new LambdaQueryWrapper<KnowledgeDocEntity>()
                .select(KnowledgeDocEntity::getId, KnowledgeDocEntity::getOwner,
                        KnowledgeDocEntity::getVersion, KnowledgeDocEntity::getState)
                .in(KnowledgeDocEntity::getState, "ready", "deleted"));
    }

    default List<Map<String, Object>> adminPage(Long owner, String state, String query,
                                                 int offset, int limit) {
        return selectMaps(adminQuery(owner, state, query)
                .select("id", "owner", "file_id", "name", "version", "state", "media_type",
                        "error", "claimed")
                .orderByDesc("id")
                .last("LIMIT " + limit + " OFFSET " + offset));
    }

    default List<Map<String, Object>> exportRows(Long owner, String state, String query) {
        return selectMaps(adminQuery(owner, state, query)
                .select("id", "owner", "file_id", "name", "version", "state", "media_type",
                        "error")
                .orderByAsc("id")
                .last("LIMIT 10000"));
    }

    private QueryWrapper<KnowledgeDocEntity> adminQuery(Long owner, String state, String query) {
        String keyword = query == null ? "" : query.strip();
        return new QueryWrapper<KnowledgeDocEntity>()
                .eq(owner != null, "owner", owner)
                .eq(state != null && !state.isBlank(), "state", state)
                .like(!keyword.isEmpty(), "name", keyword);
    }

    default KnowledgeDocEntity findAny(String id) {
        return selectById(id);
    }

    default int retry(String id) {
        return update(null, new LambdaUpdateWrapper<KnowledgeDocEntity>()
                .eq(KnowledgeDocEntity::getId, id)
                .eq(KnowledgeDocEntity::getState, "failed")
                .set(KnowledgeDocEntity::getState, "queued")
                .set(KnowledgeDocEntity::getError, null)
                .set(KnowledgeDocEntity::getClaimed, null)
                .setSql("version=version+1"));
    }
}