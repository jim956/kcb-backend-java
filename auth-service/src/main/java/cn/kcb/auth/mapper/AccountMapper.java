package cn.kcb.auth.mapper;

import cn.kcb.auth.entity.Account;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface AccountMapper extends BaseMapper<Account> {
    @Select("SELECT id,login,display_name,password_hash,administrator FROM account WHERE login=#{login}")
    Account byLogin(@Param("login") String login);

    @Select("SELECT administrator FROM account WHERE id=#{owner}")
    Boolean admin(@Param("owner") long owner);

    @Insert("INSERT INTO account(login,display_name,password_hash) VALUES(#{login},#{name},#{hash}) "
            + "ON DUPLICATE KEY UPDATE login=VALUES(login)")
    void seed(@Param("login") String login, @Param("name") String name, @Param("hash") String hash);

    @Insert("INSERT INTO account(login,display_name,password_hash,administrator) "
            + "VALUES('admin','管理员',#{hash},TRUE) ON DUPLICATE KEY UPDATE login=VALUES(login)")
    void bootstrapAdmin(@Param("hash") String hash);
}