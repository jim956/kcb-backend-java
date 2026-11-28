package cn.kcb.knowledge.mapper;

import cn.kcb.knowledge.entity.KnowledgeEventEntity;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.springframework.dao.DuplicateKeyException;

@Mapper
public interface KnowledgeEventMapper extends BaseMapper<KnowledgeEventEntity> {
    default List<KnowledgeEventEntity> unsent(int limit) {
        return selectList(new LambdaQueryWrapper<KnowledgeEventEntity>()
                .eq(KnowledgeEventEntity::getSent, false)
                .last("LIMIT " + limit));
    }

    default void sent(String id) {
        update(null, new LambdaUpdateWrapper<KnowledgeEventEntity>()
                .eq(KnowledgeEventEntity::getId, id)
                .set(KnowledgeEventEntity::getSent, true));
    }

    default void insertIgnore(String id, String doc, long version, boolean deleted, String domain) {
        KnowledgeEventEntity event = new KnowledgeEventEntity();
        event.setId(id);
        event.setDoc(doc);
        event.setVersion(version);
        event.setDeleted(deleted);
        event.setSent(false);
        event.setDomain(domain);
        try {
            insert(event);
        } catch (DuplicateKeyException ignored) {
            // 幂等：事件已存在时忽略重复写入
        }
    }
}