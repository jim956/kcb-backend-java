package cn.kcb.assistant.mapper;

import cn.kcb.assistant.entity.AiRoomEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface AiRoomMapper extends BaseMapper<AiRoomEntity> {
    @Select("SELECT COUNT(*) FROM ai_room WHERE id=#{room} AND owner=#{owner}")
    int owned(@Param("room") String room, @Param("owner") long owner);
}