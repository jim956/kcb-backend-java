package cn.kcb.assistant.mapper;

import cn.kcb.assistant.entity.AiMessageEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface AiMessageMapper extends BaseMapper<AiMessageEntity> {
    @Select("SELECT id,room,parent,role,content,attachment,checkpoint,sources "
            + "FROM ai_message WHERE room=#{room} AND id=#{id}")
    AiMessageEntity find(@Param("room") String room, @Param("id") String id);

    @Select("SELECT m.id,m.room,m.parent,m.role,m.content,m.attachment,m.checkpoint,m.sources "
            + "FROM ai_message m JOIN ai_room r ON r.id=m.room WHERE m.id=#{id} AND r.owner=#{owner}")
    AiMessageEntity owned(@Param("owner") long owner, @Param("id") String id);

    @Select("SELECT COUNT(*) FROM ai_message WHERE room=#{room} AND id=#{id}")
    int exists(@Param("room") String room, @Param("id") String id);
}