package cn.kcb.timetable.mapper;

import cn.kcb.timetable.entity.KnowledgeEventOutboxEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface KnowledgeEventOutboxMapper extends BaseMapper<KnowledgeEventOutboxEntity> {
    @Select("SELECT id,doc,version,deleted,published,created_at FROM knowledge_event_outbox "
            + "WHERE published=FALSE LIMIT #{limit}")
    List<KnowledgeEventOutboxEntity> unpublished(@Param("limit") int limit);

    @Update("UPDATE knowledge_event_outbox SET published=TRUE WHERE id=#{id}")
    void published(@Param("id") String id);
}