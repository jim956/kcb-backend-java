package cn.kcb.timetable.mapper;

import cn.kcb.timetable.entity.EmptyWeekEntity;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.time.LocalDate;
import org.apache.ibatis.annotations.Mapper;
import org.springframework.dao.DuplicateKeyException;

@Mapper
public interface EmptyWeekMapper extends BaseMapper<EmptyWeekEntity> {
    default int exists(long termId, LocalDate monday) {
        return selectCount(new LambdaQueryWrapper<EmptyWeekEntity>()
                .eq(EmptyWeekEntity::getTermId, termId)
                .eq(EmptyWeekEntity::getMonday, monday)).intValue();
    }

    default void upsert(long termId, LocalDate monday) {
        if (exists(termId, monday) > 0) {
            return;
        }
        EmptyWeekEntity week = new EmptyWeekEntity();
        week.setTermId(termId);
        week.setMonday(monday);
        try {
            insert(week);
        } catch (DuplicateKeyException ignored) {
            // 已存在即为目标状态
        }
    }
}