package cn.kcb.timetable.mapper;

import cn.kcb.timetable.entity.TermEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface TermMapper extends BaseMapper<TermEntity> {
    @Select("SELECT id,owner,name,monday,weeks,zone,version FROM term "
            + "WHERE owner=#{owner} AND id=#{id} FOR UPDATE")
    TermEntity selectForUpdate(@Param("owner") long owner, @Param("id") long id);

    @Update("UPDATE term SET version=version+1 WHERE id=#{id}")
    void bump(@Param("id") long id);

    @Select("SELECT version FROM term WHERE id=#{id}")
    Long version(@Param("id") long id);
}