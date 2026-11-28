package cn.kcb.timetable.mapper;

import cn.kcb.timetable.entity.FriendView;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface FriendshipMapper {
    @Select("""
            SELECT IF(low_id=#{owner},high_id,low_id) AS other_id,accepted,
                   requester<>#{owner} AS incoming
            FROM friendship WHERE low_id=#{owner} OR high_id=#{owner}
            ORDER BY accepted DESC,other_id
            """)
    List<FriendView> friends(@Param("owner") long owner);

    @Select("SELECT COUNT(*) FROM friendship WHERE low_id=#{lo} AND high_id=#{hi} AND accepted=TRUE")
    int connected(@Param("lo") long lo, @Param("hi") long hi);

    @Insert("INSERT IGNORE INTO friendship(low_id,high_id,requester,accepted) "
            + "VALUES(#{lo},#{hi},#{requester},FALSE)")
    int insertIgnore(@Param("lo") long lo, @Param("hi") long hi, @Param("requester") long requester);

    @Update("UPDATE friendship SET accepted=TRUE WHERE low_id=#{lo} AND high_id=#{hi} "
            + "AND requester<>#{owner}")
    int accept(@Param("lo") long lo, @Param("hi") long hi, @Param("owner") long owner);
}