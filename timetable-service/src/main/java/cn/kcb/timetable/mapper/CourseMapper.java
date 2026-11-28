package cn.kcb.timetable.mapper;

import cn.kcb.timetable.entity.CourseEntity;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface CourseMapper extends BaseMapper<CourseEntity> {
    default CourseEntity find(long termId, String name, String teacher) {
        return selectOne(new LambdaQueryWrapper<CourseEntity>()
                .eq(CourseEntity::getTermId, termId)
                .eq(CourseEntity::getName, name)
                .eq(CourseEntity::getTeacher, teacher)
                .orderByAsc(CourseEntity::getId)
                .last("LIMIT 1"));
    }

    default int countInTerm(long id, long termId) {
        return selectCount(new LambdaQueryWrapper<CourseEntity>()
                .eq(CourseEntity::getId, id)
                .eq(CourseEntity::getTermId, termId)).intValue();
    }

    default void updateName(long id, long termId, String name, String teacher) {
        update(null, new LambdaUpdateWrapper<CourseEntity>()
                .eq(CourseEntity::getId, id)
                .eq(CourseEntity::getTermId, termId)
                .set(CourseEntity::getName, name)
                .set(CourseEntity::getTeacher, teacher));
    }
}