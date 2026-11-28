package cn.kcb.assistant.mapper;

import cn.kcb.assistant.entity.AiRoomEntity;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface AiRoomMapper extends BaseMapper<AiRoomEntity> {
    default int owned(String room, long owner) {
        return selectCount(new LambdaQueryWrapper<AiRoomEntity>()
                .eq(AiRoomEntity::getId, room)
                .eq(AiRoomEntity::getOwner, owner)).intValue();
    }
}