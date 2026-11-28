package cn.kcb.knowledge.mapper;

import cn.kcb.knowledge.entity.KnowledgeDocEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface KnowledgeDocMapper extends BaseMapper<KnowledgeDocEntity> {
    String COLUMNS = "id,owner,file_id,name,version,state,payload,media_type,claimed,error";

    @Select("SELECT " + COLUMNS + " FROM knowledge_doc WHERE owner=#{owner} AND state<>'deleted' "
            + "ORDER BY name")
    List<KnowledgeDocEntity> listByOwner(@Param("owner") long owner);

    @Select("SELECT " + COLUMNS + " FROM knowledge_doc WHERE owner=#{owner} AND id=#{id} "
            + "AND state<>'deleted'")
    KnowledgeDocEntity find(@Param("owner") long owner, @Param("id") String id);

    @Select("SELECT " + COLUMNS + " FROM knowledge_doc WHERE id=#{id}")
    KnowledgeDocEntity snapshot(@Param("id") String id);

    @Select("SELECT " + COLUMNS + " FROM knowledge_doc WHERE id=#{id} FOR UPDATE")
    KnowledgeDocEntity snapshotForUpdate(@Param("id") String id);

    @Select("""
            SELECT id,owner,file_id,name,version,state,payload,media_type,claimed,error
            FROM knowledge_doc
            WHERE state='queued' OR (state IN ('parsing','indexing')
              AND claimed<CURRENT_TIMESTAMP-INTERVAL 15 MINUTE)
            LIMIT 1 FOR UPDATE SKIP LOCKED
            """)
    KnowledgeDocEntity work();

    @Update("UPDATE knowledge_doc SET state='parsing',claimed=CURRENT_TIMESTAMP WHERE id=#{id}")
    void claim(@Param("id") String id);

    @Update("UPDATE knowledge_doc SET state='indexing' WHERE id=#{id} AND version=#{version}")
    int indexing(@Param("id") String id, @Param("version") long version);

    @Update("UPDATE knowledge_doc SET state='ready',payload=NULL WHERE id=#{id} "
            + "AND version=#{version} AND state='indexing'")
    int ready(@Param("id") String id, @Param("version") long version);

    @Update("UPDATE knowledge_doc SET state='failed',error=#{error} WHERE id=#{id} "
            + "AND version=#{version}")
    void failed(@Param("id") String id, @Param("version") long version,
                @Param("error") String error);

    @Update("UPDATE knowledge_doc SET version=version+1,state='deleted',payload=NULL "
            + "WHERE owner=#{owner} AND id=#{id} AND state<>'deleted'")
    int delete(@Param("owner") long owner, @Param("id") String id);

    @Select("SELECT version FROM knowledge_doc WHERE id=#{id}")
    Long version(@Param("id") String id);

    @Select("SELECT id,owner,version,state FROM knowledge_doc WHERE state IN ('ready','deleted')")
    List<KnowledgeDocEntity> projectionSources();
}