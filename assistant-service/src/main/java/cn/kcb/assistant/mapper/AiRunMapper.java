package cn.kcb.assistant.mapper;

import cn.kcb.assistant.entity.AiRunEntity;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface AiRunMapper extends BaseMapper<AiRunEntity> {
    default AiRunEntity find(long owner, String id) {
        return selectOne(new LambdaQueryWrapper<AiRunEntity>()
                .eq(AiRunEntity::getId, id)
                .eq(AiRunEntity::getOwner, owner));
    }

    default String selected(long owner, String answer) {
        AiRunEntity run = selectOne(new LambdaQueryWrapper<AiRunEntity>()
                .select(AiRunEntity::getSelected)
                .eq(AiRunEntity::getOwner, owner)
                .eq(AiRunEntity::getAnswer, answer));
        return run == null ? null : run.getSelected();
    }

    default AiRunEntity scope(String id) {
        return selectOne(new LambdaQueryWrapper<AiRunEntity>()
                .select(AiRunEntity::getId, AiRunEntity::getOwner, AiRunEntity::getSelected)
                .eq(AiRunEntity::getId, id)
                .eq(AiRunEntity::getState, "running"));
    }

    default String lock(String id) {
        AiRunEntity run = selectOne(new LambdaQueryWrapper<AiRunEntity>()
                .select(AiRunEntity::getId)
                .eq(AiRunEntity::getId, id)
                .last("FOR UPDATE"));
        return run == null ? null : run.getId();
    }

    default void touch(String id) {
        update(null, new LambdaUpdateWrapper<AiRunEntity>()
                .eq(AiRunEntity::getId, id)
                .set(AiRunEntity::getUpdated, LocalDateTime.now()));
    }

    default void complete(String id, String answer) {
        update(null, new LambdaUpdateWrapper<AiRunEntity>()
                .eq(AiRunEntity::getId, id)
                .set(AiRunEntity::getState, "complete")
                .set(AiRunEntity::getAnswer, answer));
    }

    default int fail(String id, String reason) {
        return update(null, new LambdaUpdateWrapper<AiRunEntity>()
                .eq(AiRunEntity::getId, id)
                .eq(AiRunEntity::getState, "running")
                .set(AiRunEntity::getState, "failed")
                .set(AiRunEntity::getError, reason));
    }

    default List<String> expired() {
        return selectList(new LambdaQueryWrapper<AiRunEntity>()
                .select(AiRunEntity::getId)
                .eq(AiRunEntity::getState, "running")
                .lt(AiRunEntity::getUpdated, LocalDateTime.now().minusMinutes(15)))
                .stream().map(AiRunEntity::getId).toList();
    }

    default int cancel(String id) {
        return update(null, new LambdaUpdateWrapper<AiRunEntity>()
                .eq(AiRunEntity::getId, id)
                .eq(AiRunEntity::getState, "running")
                .set(AiRunEntity::getState, "failed")
                .set(AiRunEntity::getError, "管理员取消"));
    }

    default long runningInRoom(String room) {
        return selectCount(new LambdaQueryWrapper<AiRunEntity>()
                .eq(AiRunEntity::getState, "running")
                .apply("branch IN (SELECT id FROM ai_branch WHERE room = {0})", room));
    }
}