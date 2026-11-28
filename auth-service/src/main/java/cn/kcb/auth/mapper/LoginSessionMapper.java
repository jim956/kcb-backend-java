package cn.kcb.auth.mapper;

import cn.kcb.auth.entity.LoginSession;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface LoginSessionMapper extends BaseMapper<LoginSession> {
    @Insert("INSERT INTO login_session VALUES(#{id},#{owner},#{hash},DATE_ADD(CURRENT_TIMESTAMP,INTERVAL 30 DAY))")
    void open(@Param("id") String id, @Param("owner") long owner, @Param("hash") String hash);

    @Select("SELECT id,owner,refresh_hash,expires_at FROM login_session "
            + "WHERE refresh_hash=#{hash} AND expires_at>CURRENT_TIMESTAMP FOR UPDATE")
    LoginSession lock(@Param("hash") String hash);

    @Update("UPDATE login_session SET refresh_hash=#{hash} WHERE id=#{id}")
    void rotate(@Param("id") String id, @Param("hash") String hash);

    @Select("SELECT COUNT(*) FROM login_session WHERE id=#{id} AND owner=#{owner} AND expires_at>CURRENT_TIMESTAMP")
    int active(@Param("id") String id, @Param("owner") long owner);

    @Delete("DELETE FROM login_session WHERE refresh_hash=#{hash}")
    void close(@Param("hash") String hash);
}