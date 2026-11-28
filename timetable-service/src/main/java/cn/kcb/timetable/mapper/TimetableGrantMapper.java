package cn.kcb.timetable.mapper;

import cn.kcb.timetable.entity.TimetableGrantEntity;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.springframework.dao.DuplicateKeyException;

@Mapper
public interface TimetableGrantMapper extends BaseMapper<TimetableGrantEntity> {
    default void upsert(long owner, String audience, long target, String detail) {
        TimetableGrantEntity existing = selectOne(new LambdaQueryWrapper<TimetableGrantEntity>()
                .eq(TimetableGrantEntity::getOwner, owner)
                .eq(TimetableGrantEntity::getAudience, audience)
                .eq(TimetableGrantEntity::getTarget, target));
        if (existing == null) {
            TimetableGrantEntity grant = new TimetableGrantEntity();
            grant.setOwner(owner);
            grant.setAudience(audience);
            grant.setTarget(target);
            grant.setDetail(detail);
            try {
                insert(grant);
                return;
            } catch (DuplicateKeyException ignored) {
                // 并发写入时回退为更新
            }
        }
        update(null, new LambdaUpdateWrapper<TimetableGrantEntity>()
                .eq(TimetableGrantEntity::getOwner, owner)
                .eq(TimetableGrantEntity::getAudience, audience)
                .eq(TimetableGrantEntity::getTarget, target)
                .set(TimetableGrantEntity::getDetail, detail));
    }

    default String detail(long owner, String audience, long target) {
        TimetableGrantEntity grant = selectOne(new LambdaQueryWrapper<TimetableGrantEntity>()
                .select(TimetableGrantEntity::getDetail)
                .eq(TimetableGrantEntity::getOwner, owner)
                .eq(TimetableGrantEntity::getAudience, audience)
                .eq(TimetableGrantEntity::getTarget, target));
        return grant == null ? null : grant.getDetail();
    }

    default void deleteGroup(long owner, long group) {
        delete(new LambdaQueryWrapper<TimetableGrantEntity>()
                .eq(TimetableGrantEntity::getOwner, owner)
                .eq(TimetableGrantEntity::getAudience, "group")
                .eq(TimetableGrantEntity::getTarget, group));
    }
}