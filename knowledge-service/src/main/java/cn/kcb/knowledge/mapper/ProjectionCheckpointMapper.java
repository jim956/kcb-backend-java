package cn.kcb.knowledge.mapper;

import cn.kcb.knowledge.entity.ProjectionCheckpointEntity;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.springframework.dao.DuplicateKeyException;

@Mapper
public interface ProjectionCheckpointMapper extends BaseMapper<ProjectionCheckpointEntity> {
    default Long version(String domain, String sourceId) {
        ProjectionCheckpointEntity checkpoint = selectOne(new LambdaQueryWrapper<ProjectionCheckpointEntity>()
                .select(ProjectionCheckpointEntity::getVersion)
                .eq(ProjectionCheckpointEntity::getDomain, domain)
                .eq(ProjectionCheckpointEntity::getSourceId, sourceId));
        return checkpoint == null ? null : checkpoint.getVersion();
    }

    default void upsert(String domain, String sourceId, long version, boolean deleted, String eventId) {
        ProjectionCheckpointEntity checkpoint = selectOne(new LambdaQueryWrapper<ProjectionCheckpointEntity>()
                .eq(ProjectionCheckpointEntity::getDomain, domain)
                .eq(ProjectionCheckpointEntity::getSourceId, sourceId));
        if (checkpoint == null) {
            ProjectionCheckpointEntity row = new ProjectionCheckpointEntity();
            row.setDomain(domain);
            row.setSourceId(sourceId);
            row.setVersion(version);
            row.setDeleted(deleted);
            row.setEventId(eventId);
            try {
                insert(row);
                return;
            } catch (DuplicateKeyException ignored) {
                // 并发写入时回退为更新
            }
        }
        update(null, new LambdaUpdateWrapper<ProjectionCheckpointEntity>()
                .eq(ProjectionCheckpointEntity::getDomain, domain)
                .eq(ProjectionCheckpointEntity::getSourceId, sourceId)
                .set(ProjectionCheckpointEntity::getVersion, version)
                .set(ProjectionCheckpointEntity::getDeleted, deleted)
                .set(ProjectionCheckpointEntity::getEventId, eventId));
    }
}