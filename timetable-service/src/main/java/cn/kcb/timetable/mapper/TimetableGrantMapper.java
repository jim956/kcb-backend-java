package cn.kcb.timetable.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface TimetableGrantMapper {
    @Insert("INSERT INTO timetable_grant(owner,audience,target,detail) "
            + "VALUES(#{owner},#{audience},#{target},#{detail}) "
            + "ON DUPLICATE KEY UPDATE detail=VALUES(detail)")
    void upsert(@Param("owner") long owner, @Param("audience") String audience,
                @Param("target") long target, @Param("detail") String detail);

    @Select("SELECT detail FROM timetable_grant WHERE owner=#{owner} AND audience=#{audience} "
            + "AND target=#{target}")
    String detail(@Param("owner") long owner, @Param("audience") String audience,
                  @Param("target") long target);

    @Delete("DELETE FROM timetable_grant WHERE owner=#{owner} AND audience='group' AND target=#{group}")
    void deleteGroup(@Param("owner") long owner, @Param("group") long group);
}