package cn.kcb.assistant.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface AiUsageMapper {
    @Insert("INSERT INTO ai_usage(owner,day,runs) VALUES(#{owner},CURRENT_DATE,1) "
            + "ON DUPLICATE KEY UPDATE runs=runs+1")
    void increment(@Param("owner") long owner);

    @Select("SELECT runs FROM ai_usage WHERE owner=#{owner} AND day=CURRENT_DATE")
    Integer runs(@Param("owner") long owner);
}