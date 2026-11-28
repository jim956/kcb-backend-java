package cn.kcb.timetable.mapper;

import cn.kcb.timetable.entity.ExceptionView;
import java.time.LocalDate;
import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface ScheduleExceptionMapper {
    @Insert("""
            INSERT INTO schedule_exception(rule_id,original_date,target_date,first_slot,last_slot)
            VALUES(#{ruleId},#{originalDate},#{targetDate},#{firstSlot},#{lastSlot})
            ON DUPLICATE KEY UPDATE target_date=VALUES(target_date),
              first_slot=VALUES(first_slot),last_slot=VALUES(last_slot)
            """)
    void upsert(@Param("ruleId") long ruleId, @Param("originalDate") LocalDate originalDate,
                @Param("targetDate") LocalDate targetDate, @Param("firstSlot") Integer firstSlot,
                @Param("lastSlot") Integer lastSlot);

    @Select("SELECT e.rule_id,e.original_date,e.target_date,e.first_slot,e.last_slot "
            + "FROM schedule_exception e JOIN course_rule r ON r.id=e.rule_id WHERE r.term_id=#{term}")
    List<ExceptionView> selectByTerm(@Param("term") long term);

    @Select("SELECT rule_id,original_date,target_date,first_slot,last_slot "
            + "FROM schedule_exception WHERE rule_id=#{rule} ORDER BY original_date")
    List<ExceptionView> selectByRule(@Param("rule") long rule);

    @Delete("DELETE FROM schedule_exception WHERE rule_id=#{rule} AND original_date=#{date}")
    int delete(@Param("rule") long rule, @Param("date") LocalDate date);
}