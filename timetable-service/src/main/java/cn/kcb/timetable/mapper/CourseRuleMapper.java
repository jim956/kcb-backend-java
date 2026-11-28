package cn.kcb.timetable.mapper;

import cn.kcb.timetable.entity.CourseRuleEntity;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface CourseRuleMapper extends BaseMapper<CourseRuleEntity> {
    default int countByCourse(long courseId) {
        return selectCount(new LambdaQueryWrapper<CourseRuleEntity>()
                .eq(CourseRuleEntity::getCourseId, courseId)).intValue();
    }

    default int deleteRule(long term, long id) {
        return delete(new LambdaQueryWrapper<CourseRuleEntity>()
                .eq(CourseRuleEntity::getTermId, term)
                .eq(CourseRuleEntity::getId, id));
    }
}