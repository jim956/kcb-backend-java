package cn.kcb.assistant.mapper;

import cn.kcb.assistant.entity.AiEventView;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface AiEventMapper {
    @Select("SELECT COALESCE(MAX(seq),0)+1 FROM ai_event WHERE run_id=#{run}")
    long nextSeq(@Param("run") String run);

    @Insert("INSERT INTO ai_event(run_id,seq,type,body) VALUES(#{run},#{seq},#{type},#{body})")
    void insert(@Param("run") String run, @Param("seq") long seq,
                @Param("type") String type, @Param("body") String body);

    @Select("SELECT seq,type,body,CAST(created AS CHAR) AS time FROM ai_event "
            + "WHERE run_id=#{run} AND seq>#{after} ORDER BY seq LIMIT 100")
    List<AiEventView> events(@Param("run") String run, @Param("after") long after);
}