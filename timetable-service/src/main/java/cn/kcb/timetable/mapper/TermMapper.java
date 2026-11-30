package cn.kcb.timetable.mapper;

import cn.kcb.timetable.entity.TermEntity;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface TermMapper extends BaseMapper<TermEntity> {
    default TermEntity selectForUpdate(long owner, long id) {
        return selectOne(new LambdaQueryWrapper<TermEntity>()
                .eq(TermEntity::getOwner, owner)
                .eq(TermEntity::getId, id)
                .last("FOR UPDATE"));
    }

    default TermEntity selectForUpdateById(long id) {
        return selectOne(new LambdaQueryWrapper<TermEntity>()
                .eq(TermEntity::getId, id)
                .last("FOR UPDATE"));
    }

    default void bump(long id) {
        update(null, new LambdaUpdateWrapper<TermEntity>()
                .eq(TermEntity::getId, id)
                .setIncrBy(TermEntity::getVersion, 1));
    }

    default Long version(long id) {
        TermEntity term = selectOne(new LambdaQueryWrapper<TermEntity>()
                .select(TermEntity::getVersion)
                .eq(TermEntity::getId, id));
        return term == null ? null : term.getVersion();
    }
}