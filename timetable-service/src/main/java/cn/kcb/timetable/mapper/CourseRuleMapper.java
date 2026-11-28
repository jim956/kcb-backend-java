package cn.kcb.timetable.mapper;

import cn.kcb.timetable.entity.CourseRuleEntity;
import cn.kcb.timetable.entity.CourseRuleView;
import cn.kcb.timetable.entity.ProjectionPieceView;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface CourseRuleMapper extends BaseMapper<CourseRuleEntity> {
    @Select("SELECT r.id,c.name AS course,r.weekday,r.first_slot,r.last_slot,r.weeks,r.location,"
            + "c.teacher,r.course_id FROM course_rule r JOIN course c ON c.id=r.course_id "
            + "WHERE r.term_id=#{term} ORDER BY r.id")
    List<CourseRuleView> selectViews(@Param("term") long term);

    @Select("SELECT COUNT(*) FROM course_rule WHERE course_id=#{courseId}")
    int countByCourse(@Param("courseId") long courseId);

    @Select("SELECT r.id AS position,1 AS page,c.name AS text,c.name AS course,c.teacher,r.location "
            + "FROM course_rule r JOIN course c ON c.id=r.course_id WHERE r.term_id=#{termId}")
    List<ProjectionPieceView> projectionPieces(@Param("termId") long termId);

    @Delete("DELETE FROM course_rule WHERE term_id=#{term} AND id=#{id}")
    int deleteRule(@Param("term") long term, @Param("id") long id);
}