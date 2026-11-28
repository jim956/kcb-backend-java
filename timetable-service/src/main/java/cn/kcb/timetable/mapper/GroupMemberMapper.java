package cn.kcb.timetable.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface GroupMemberMapper {
    @Select("SELECT COUNT(*) FROM group_member WHERE group_id=#{group} AND member=#{user} "
            + "AND accepted=TRUE")
    int member(@Param("group") long group, @Param("user") long user);

    @Select("SELECT member FROM group_member WHERE group_id=#{group} AND accepted=TRUE ORDER BY member")
    List<Long> members(@Param("group") long group);

    @Insert("INSERT IGNORE INTO group_member(group_id,member,accepted) VALUES(#{group},#{member},FALSE)")
    int insertIgnore(@Param("group") long group, @Param("member") long member);

    @Insert("INSERT INTO group_member(group_id,member,accepted) VALUES(#{group},#{member},TRUE)")
    void insertOwner(@Param("group") long group, @Param("member") long member);

    @Update("UPDATE group_member SET accepted=TRUE WHERE group_id=#{group} AND member=#{member}")
    int accept(@Param("group") long group, @Param("member") long member);

    @Delete("DELETE FROM group_member WHERE group_id=#{group} AND member=#{member}")
    void delete(@Param("group") long group, @Param("member") long member);
}