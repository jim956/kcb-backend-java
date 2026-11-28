package cn.kcb.timetable.mapper;

import cn.kcb.timetable.entity.GroupView;
import cn.kcb.timetable.entity.StudyGroupEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface StudyGroupMapper extends BaseMapper<StudyGroupEntity> {
    @Select("SELECT g.id,g.name,m.accepted FROM group_member m "
            + "JOIN study_group g ON g.id=m.group_id WHERE m.member=#{owner} ORDER BY g.id")
    List<GroupView> groups(@Param("owner") long owner);
}