package cn.kcb.timetable.mapper;

import cn.kcb.timetable.entity.SocialEventEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface SocialEventMapper extends BaseMapper<SocialEventEntity> {
    @Select("SELECT id,recipient,kind,source,delivered,created_at FROM social_event "
            + "WHERE delivered=FALSE LIMIT #{limit}")
    List<SocialEventEntity> undelivered(@Param("limit") int limit);

    @Update("UPDATE social_event SET delivered=TRUE WHERE id=#{id}")
    void delivered(@Param("id") String id);
}