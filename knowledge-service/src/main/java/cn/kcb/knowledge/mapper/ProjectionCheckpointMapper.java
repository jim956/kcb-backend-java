package cn.kcb.knowledge.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface ProjectionCheckpointMapper {
    @Select("SELECT version FROM projection_checkpoint WHERE domain=#{domain} "
            + "AND source_id=#{sourceId}")
    Long version(@Param("domain") String domain, @Param("sourceId") String sourceId);

    @Insert("""
            INSERT INTO projection_checkpoint(domain,source_id,version,deleted,event_id)
            VALUES(#{domain},#{sourceId},#{version},#{deleted},#{eventId})
            ON DUPLICATE KEY UPDATE version=VALUES(version),deleted=VALUES(deleted),
              event_id=VALUES(event_id)
            """)
    void upsert(@Param("domain") String domain, @Param("sourceId") String sourceId,
                @Param("version") long version, @Param("deleted") boolean deleted,
                @Param("eventId") String eventId);
}