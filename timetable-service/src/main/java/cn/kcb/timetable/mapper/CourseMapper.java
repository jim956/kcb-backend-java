package cn.kcb.timetable.mapper;

import cn.kcb.timetable.entity.CourseEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface CourseMapper extends BaseMapper<CourseEntity> {
    @Select("SELECT id,term_id,name,teacher FROM course "
            + "WHERE term_id=#{termId} AND name=#{name} AND teacher=#{teacher} ORDER BY id LIMIT 1")
    CourseEntity find(@Param("termId") long termId, @Param("name") String name,
                      @Param("teacher") String teacher);

    @Select("SELECT COUNT(*) FROM course WHERE id=#{id} AND term_id=#{termId}")
    int countInTerm(@Param("id") long id, @Param("termId") long termId);

    @Update("UPDATE course SET name=#{name},teacher=#{teacher} WHERE id=#{id} AND term_id=#{termId}")
    void updateName(@Param("id") long id, @Param("termId") long termId,
                    @Param("name") String name, @Param("teacher") String teacher);
}