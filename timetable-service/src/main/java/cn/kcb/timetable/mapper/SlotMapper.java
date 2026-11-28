package cn.kcb.timetable.mapper;

import cn.kcb.timetable.entity.SlotEntity;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface SlotMapper {
    @Select("SELECT term_id,number,start_time,end_time FROM slot WHERE term_id=#{term} ORDER BY number")
    List<SlotEntity> selectByTerm(@Param("term") long term);

    @Insert("INSERT INTO slot(term_id,number,start_time,end_time) "
            + "VALUES(#{termId},#{number},#{startTime},#{endTime})")
    void insert(SlotEntity slot);
}