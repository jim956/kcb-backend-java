package cn.kcb.timetable.mapper;

import java.time.LocalDate;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface EmptyWeekMapper {
    @Select("SELECT COUNT(*) FROM empty_week WHERE term_id=#{termId} AND monday=#{monday}")
    int exists(@Param("termId") long termId, @Param("monday") LocalDate monday);

    @Insert("INSERT INTO empty_week(term_id,monday) VALUES(#{termId},#{monday}) "
            + "ON DUPLICATE KEY UPDATE monday=VALUES(monday)")
    void upsert(@Param("termId") long termId, @Param("monday") LocalDate monday);
}