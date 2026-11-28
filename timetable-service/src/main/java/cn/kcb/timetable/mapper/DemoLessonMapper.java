package cn.kcb.timetable.mapper;

import cn.kcb.timetable.entity.DemoLessonEntity;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface DemoLessonMapper extends BaseMapper<DemoLessonEntity> {
    default List<DemoLessonEntity> ordered() {
        return selectList(new LambdaQueryWrapper<DemoLessonEntity>()
                .orderByAsc(DemoLessonEntity::getStartTime));
    }
}