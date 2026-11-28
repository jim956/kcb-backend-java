package cn.kcb.assistant.mapper;

import cn.kcb.assistant.entity.AiMessageEntity;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface AiMessageMapper extends BaseMapper<AiMessageEntity> {
    default AiMessageEntity find(String room, String id) {
        return selectOne(new LambdaQueryWrapper<AiMessageEntity>()
                .eq(AiMessageEntity::getRoom, room)
                .eq(AiMessageEntity::getId, id));
    }

    default AiMessageEntity owned(long owner, String id) {
        return selectOne(new LambdaQueryWrapper<AiMessageEntity>()
                .eq(AiMessageEntity::getId, id)
                .apply("room IN (SELECT id FROM ai_room WHERE owner = {0})", owner));
    }

    default int exists(String room, String id) {
        return selectCount(new LambdaQueryWrapper<AiMessageEntity>()
                .eq(AiMessageEntity::getRoom, room)
                .eq(AiMessageEntity::getId, id)).intValue();
    }
}