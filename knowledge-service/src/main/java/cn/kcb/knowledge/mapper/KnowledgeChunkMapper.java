package cn.kcb.knowledge.mapper;

import cn.kcb.knowledge.entity.KnowledgeChunkEntity;
import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface KnowledgeChunkMapper {
    @Select("SELECT doc,version,position,page,text,vector FROM knowledge_chunk "
            + "WHERE doc=#{doc} AND version=#{version} ORDER BY position")
    List<KnowledgeChunkEntity> select(@Param("doc") String doc, @Param("version") long version);

    @Insert("INSERT INTO knowledge_chunk(doc,version,position,page,text,vector) "
            + "VALUES(#{doc},#{version},#{position},#{page},#{text},#{vector})")
    void insert(KnowledgeChunkEntity chunk);

    @Delete("DELETE FROM knowledge_chunk WHERE doc=#{doc}")
    void deleteByDoc(@Param("doc") String doc);
}