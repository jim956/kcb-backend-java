package cn.kcb.assistant.mapper;

import cn.kcb.assistant.entity.AiRunEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface AiRunMapper extends BaseMapper<AiRunEntity> {
    @Select("SELECT id,branch,owner,state,selected,question,answer,error,created,updated "
            + "FROM ai_run WHERE id=#{id} AND owner=#{owner}")
    AiRunEntity find(@Param("owner") long owner, @Param("id") String id);

    @Select("SELECT selected FROM ai_run WHERE owner=#{owner} AND answer=#{answer}")
    String selected(@Param("owner") long owner, @Param("answer") String answer);

    @Select("SELECT id,owner,selected FROM ai_run WHERE id=#{id} AND state='running'")
    AiRunEntity scope(@Param("id") String id);

    @Select("SELECT id FROM ai_run WHERE id=#{id} FOR UPDATE")
    String lock(@Param("id") String id);

    @Update("UPDATE ai_run SET updated=CURRENT_TIMESTAMP WHERE id=#{id}")
    void touch(@Param("id") String id);

    @Update("UPDATE ai_run SET state='complete',answer=#{answer} WHERE id=#{id}")
    void complete(@Param("id") String id, @Param("answer") String answer);

    @Update("UPDATE ai_run SET state='failed',error=#{reason} WHERE id=#{id} AND state='running'")
    int fail(@Param("id") String id, @Param("reason") String reason);

    @Select("SELECT id FROM ai_run WHERE state='running' "
            + "AND updated<CURRENT_TIMESTAMP-INTERVAL 15 MINUTE")
    List<String> expired();

    @Delete("DELETE e FROM ai_event e JOIN ai_run r ON r.id=e.run_id "
            + "WHERE r.state<>'running' AND r.updated<CURRENT_TIMESTAMP-INTERVAL 7 DAY")
    void purgeEvents();
}