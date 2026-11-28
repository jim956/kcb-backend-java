package cn.kcb.assistant.mapper;

import cn.kcb.assistant.entity.AiBranchEntity;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface AiBranchMapper extends BaseMapper<AiBranchEntity> {
    default AiBranchEntity get(long owner, String id) {
        return selectOne(new LambdaQueryWrapper<AiBranchEntity>()
                .eq(AiBranchEntity::getId, id)
                .apply("room IN (SELECT id FROM ai_room WHERE owner = {0})", owner));
    }

    default AiBranchEntity getForUpdate(long owner, String id) {
        return selectOne(new LambdaQueryWrapper<AiBranchEntity>()
                .eq(AiBranchEntity::getId, id)
                .apply("room IN (SELECT id FROM ai_room WHERE owner = {0})", owner)
                .last("FOR UPDATE"));
    }

    default List<AiBranchEntity> branches(String room) {
        return selectList(new LambdaQueryWrapper<AiBranchEntity>()
                .eq(AiBranchEntity::getRoom, room)
                .orderByAsc(AiBranchEntity::getId));
    }

    default void clearRunning(String run) {
        update(null, new LambdaUpdateWrapper<AiBranchEntity>()
                .eq(AiBranchEntity::getRunning, run)
                .set(AiBranchEntity::getRunning, null));
    }
}