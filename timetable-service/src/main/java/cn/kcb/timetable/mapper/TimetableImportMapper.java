package cn.kcb.timetable.mapper;

import cn.kcb.timetable.entity.TimetableImportEntity;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface TimetableImportMapper extends BaseMapper<TimetableImportEntity> {
    default TimetableImportEntity find(long owner, String id) {
        return selectOne(new LambdaQueryWrapper<TimetableImportEntity>()
                .eq(TimetableImportEntity::getId, id)
                .eq(TimetableImportEntity::getOwner, owner));
    }

    default TimetableImportEntity findForUpdate(long owner, String id) {
        return selectOne(new LambdaQueryWrapper<TimetableImportEntity>()
                .eq(TimetableImportEntity::getId, id)
                .eq(TimetableImportEntity::getOwner, owner)
                .last("FOR UPDATE"));
    }

    default TimetableImportEntity queued(String id) {
        return selectOne(new LambdaQueryWrapper<TimetableImportEntity>()
                .eq(TimetableImportEntity::getId, id)
                .eq(TimetableImportEntity::getState, "queued")
                .last("FOR UPDATE"));
    }

    default List<String> history(long owner) {
        return selectList(new LambdaQueryWrapper<TimetableImportEntity>()
                .select(TimetableImportEntity::getId)
                .eq(TimetableImportEntity::getOwner, owner)
                .orderByAsc(TimetableImportEntity::getId))
                .stream().map(TimetableImportEntity::getId).toList();
    }

    default void parsed(String id, String draft) {
        update(null, new LambdaUpdateWrapper<TimetableImportEntity>()
                .eq(TimetableImportEntity::getId, id)
                .set(TimetableImportEntity::getState, "draft")
                .set(TimetableImportEntity::getDraft, draft)
                .set(TimetableImportEntity::getError, null)
                .setIncrBy(TimetableImportEntity::getVersion, 1));
    }

    default void redraft(String id, String draft) {
        update(null, new LambdaUpdateWrapper<TimetableImportEntity>()
                .eq(TimetableImportEntity::getId, id)
                .set(TimetableImportEntity::getDraft, draft)
                .setIncrBy(TimetableImportEntity::getVersion, 1));
    }

    default void confirmed(String id, String key, int inserted) {
        update(null, new LambdaUpdateWrapper<TimetableImportEntity>()
                .eq(TimetableImportEntity::getId, id)
                .set(TimetableImportEntity::getState, "confirmed")
                .set(TimetableImportEntity::getConfirmKey, key)
                .set(TimetableImportEntity::getInserted, inserted)
                .set(TimetableImportEntity::getPayload, null)
                .setIncrBy(TimetableImportEntity::getVersion, 1));
    }

    default void cancel(String id) {
        update(null, new LambdaUpdateWrapper<TimetableImportEntity>()
                .eq(TimetableImportEntity::getId, id)
                .set(TimetableImportEntity::getState, "cancelled")
                .set(TimetableImportEntity::getPayload, null)
                .setIncrBy(TimetableImportEntity::getVersion, 1));
    }

    default void requeue(String id) {
        update(null, new LambdaUpdateWrapper<TimetableImportEntity>()
                .eq(TimetableImportEntity::getId, id)
                .set(TimetableImportEntity::getState, "queued")
                .set(TimetableImportEntity::getDispatched, null)
                .set(TimetableImportEntity::getError, null)
                .setIncrBy(TimetableImportEntity::getVersion, 1));
    }

    default void failed(String id, String error) {
        update(null, new LambdaUpdateWrapper<TimetableImportEntity>()
                .eq(TimetableImportEntity::getId, id)
                .eq(TimetableImportEntity::getState, "queued")
                .set(TimetableImportEntity::getState, "failed")
                .set(TimetableImportEntity::getError, error)
                .setIncrBy(TimetableImportEntity::getVersion, 1));
    }

    default List<String> due() {
        LocalDateTime threshold = LocalDateTime.now().minusMinutes(2);
        return selectList(new LambdaQueryWrapper<TimetableImportEntity>()
                .select(TimetableImportEntity::getId)
                .eq(TimetableImportEntity::getState, "queued")
                .and(w -> w.isNull(TimetableImportEntity::getDispatched)
                        .or().lt(TimetableImportEntity::getDispatched, threshold))
                .last("LIMIT 16"))
                .stream().map(TimetableImportEntity::getId).toList();
    }

    default void dispatched(String id) {
        update(null, new LambdaUpdateWrapper<TimetableImportEntity>()
                .eq(TimetableImportEntity::getId, id)
                .eq(TimetableImportEntity::getState, "queued")
                .set(TimetableImportEntity::getDispatched, LocalDateTime.now()));
    }

    default List<Map<String, Object>> tasks(String state, int offset) {
        return selectMaps(new QueryWrapper<TimetableImportEntity>()
                .select("id", "owner", "term_id", "format", "state", "error", "version", "inserted")
                .eq(state != null && !state.isEmpty(), "state", state)
                .orderByAsc("id")
                .last("LIMIT 100 OFFSET " + offset));
    }

    default int retry(String id) {
        return update(null, new LambdaUpdateWrapper<TimetableImportEntity>()
                .eq(TimetableImportEntity::getId, id)
                .eq(TimetableImportEntity::getState, "failed")
                .set(TimetableImportEntity::getState, "queued")
                .set(TimetableImportEntity::getError, null)
                .set(TimetableImportEntity::getDispatched, null)
                .setIncrBy(TimetableImportEntity::getVersion, 1));
    }

    default int countByTerm(long termId) {
        return selectCount(new LambdaQueryWrapper<TimetableImportEntity>()
                .eq(TimetableImportEntity::getTermId, termId)).intValue();
    }

    default List<Map<String, Object>> exportRows(String state) {
        return selectMaps(new QueryWrapper<TimetableImportEntity>()
                .select("id", "owner", "term_id", "format", "state", "error", "version",
                        "inserted", "dispatched")
                .eq(state != null && !state.isEmpty(), "state", state)
                .orderByAsc("id")
                .last("LIMIT 10000"));
    }
}