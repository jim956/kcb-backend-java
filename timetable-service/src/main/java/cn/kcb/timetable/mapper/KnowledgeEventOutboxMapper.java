package cn.kcb.timetable.mapper;

import cn.kcb.timetable.entity.KnowledgeEventOutboxEntity;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface KnowledgeEventOutboxMapper extends BaseMapper<KnowledgeEventOutboxEntity> {
    default List<KnowledgeEventOutboxEntity> unpublished(int limit) {
        return selectList(new LambdaQueryWrapper<KnowledgeEventOutboxEntity>()
                .eq(KnowledgeEventOutboxEntity::getPublished, false)
                .last("LIMIT " + limit));
    }

    default void published(String id) {
        update(null, new LambdaUpdateWrapper<KnowledgeEventOutboxEntity>()
                .eq(KnowledgeEventOutboxEntity::getId, id)
                .set(KnowledgeEventOutboxEntity::getPublished, true));
    }
}