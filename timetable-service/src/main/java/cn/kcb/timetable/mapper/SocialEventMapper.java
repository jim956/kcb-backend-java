package cn.kcb.timetable.mapper;

import cn.kcb.timetable.entity.SocialEventEntity;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface SocialEventMapper extends BaseMapper<SocialEventEntity> {
    default List<SocialEventEntity> undelivered(int limit) {
        return selectList(new LambdaQueryWrapper<SocialEventEntity>()
                .eq(SocialEventEntity::getDelivered, false)
                .last("LIMIT " + limit));
    }

    default void delivered(String id) {
        update(null, new LambdaUpdateWrapper<SocialEventEntity>()
                .eq(SocialEventEntity::getId, id)
                .set(SocialEventEntity::getDelivered, true));
    }
}