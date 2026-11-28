package cn.kcb.timetable.mapper;

import cn.kcb.timetable.entity.DemoLessonEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface DemoLessonMapper extends BaseMapper<DemoLessonEntity> {
    @Select("SELECT id,name,location,period,start_time,end_time FROM demo_lesson ORDER BY start_time")
    List<DemoLessonEntity> ordered();
}