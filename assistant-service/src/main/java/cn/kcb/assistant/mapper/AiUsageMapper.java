package cn.kcb.assistant.mapper;

import cn.kcb.assistant.entity.AiUsageEntity;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.time.LocalDate;
import org.apache.ibatis.annotations.Mapper;
import org.springframework.dao.DuplicateKeyException;

@Mapper
public interface AiUsageMapper extends BaseMapper<AiUsageEntity> {
    default void increment(long owner) {
        LocalDate day = LocalDate.now();
        int changed = update(null, new LambdaUpdateWrapper<AiUsageEntity>()
                .eq(AiUsageEntity::getOwner, owner)
                .eq(AiUsageEntity::getDay, day)
                .setIncrBy(AiUsageEntity::getRuns, 1));
        if (changed > 0) {
            return;
        }
        AiUsageEntity usage = new AiUsageEntity();
        usage.setOwner(owner);
        usage.setDay(day);
        usage.setRuns(1);
        try {
            insert(usage);
        } catch (DuplicateKeyException ignored) {
            update(null, new LambdaUpdateWrapper<AiUsageEntity>()
                    .eq(AiUsageEntity::getOwner, owner)
                    .eq(AiUsageEntity::getDay, day)
                    .setIncrBy(AiUsageEntity::getRuns, 1));
        }
    }

    default Integer runs(long owner) {
        AiUsageEntity usage = selectOne(new LambdaQueryWrapper<AiUsageEntity>()
                .select(AiUsageEntity::getRuns)
                .eq(AiUsageEntity::getOwner, owner)
                .eq(AiUsageEntity::getDay, LocalDate.now()));
        return usage == null ? null : usage.getRuns();
    }
}