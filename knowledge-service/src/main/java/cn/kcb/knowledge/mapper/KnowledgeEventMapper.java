package cn.kcb.knowledge.mapper;

import cn.kcb.knowledge.entity.KnowledgeEventEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface KnowledgeEventMapper extends BaseMapper<KnowledgeEventEntity> {
    @Select("SELECT id,doc,version,deleted,sent,domain FROM knowledge_event "
            + "WHERE sent=FALSE LIMIT #{limit}")
    List<KnowledgeEventEntity> unsent(@Param("limit") int limit);

    @Update("UPDATE knowledge_event SET sent=TRUE WHERE id=#{id}")
    void sent(@Param("id") String id);

    @Insert("INSERT IGNORE INTO knowledge_event(id,doc,version,deleted,domain) "
            + "VALUES(#{id},#{doc},#{version},#{deleted},#{domain})")
    void insertIgnore(@Param("id") String id, @Param("doc") String doc,
                      @Param("version") long version, @Param("deleted") boolean deleted,
                      @Param("domain") String domain);
}