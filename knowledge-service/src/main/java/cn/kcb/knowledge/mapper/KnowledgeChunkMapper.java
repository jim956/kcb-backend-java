package cn.kcb.knowledge.mapper;

import cn.kcb.knowledge.entity.KnowledgeChunkEntity;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface KnowledgeChunkMapper extends BaseMapper<KnowledgeChunkEntity> {
    default List<KnowledgeChunkEntity> select(String doc, long version) {
        return selectList(new LambdaQueryWrapper<KnowledgeChunkEntity>()
                .eq(KnowledgeChunkEntity::getDoc, doc)
                .eq(KnowledgeChunkEntity::getVersion, version)
                .orderByAsc(KnowledgeChunkEntity::getPosition));
    }

    default void deleteByDoc(String doc) {
        delete(new LambdaQueryWrapper<KnowledgeChunkEntity>()
                .eq(KnowledgeChunkEntity::getDoc, doc));
    }

    default int countByDoc(String doc) {
        return selectCount(new LambdaQueryWrapper<KnowledgeChunkEntity>()
                .eq(KnowledgeChunkEntity::getDoc, doc)).intValue();
    }
}