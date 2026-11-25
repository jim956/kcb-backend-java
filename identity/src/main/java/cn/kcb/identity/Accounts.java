package cn.kcb.identity;

import org.apache.ibatis.annotations.*;

@Mapper
public interface Accounts {
    record Account(long id, String login, String displayName, String passwordHash) {}
    record Session(String id, long owner) {}

    @Select("SELECT id,login,display_name,password_hash FROM account WHERE login=#{login}")
    Account byLogin(String login);

    @Select("SELECT id,login,display_name,password_hash FROM account WHERE id=#{id}")
    Account byId(long id);

    @Insert("INSERT INTO account(login,display_name,password_hash) VALUES(#{login},#{name},#{hash}) ON DUPLICATE KEY UPDATE login=VALUES(login)")
    void seed(String login, String name, String hash);

    @Insert("INSERT INTO login_session VALUES(#{id},#{owner},#{hash},DATE_ADD(CURRENT_TIMESTAMP,INTERVAL 30 DAY))")
    void open(String id, long owner, String hash);

    @Select("SELECT id,owner FROM login_session WHERE refresh_hash=#{hash} AND expires_at>CURRENT_TIMESTAMP FOR UPDATE")
    Session lock(String hash);

    @Update("UPDATE login_session SET refresh_hash=#{hash} WHERE id=#{id}")
    void rotate(String id, String hash);

    @Select("SELECT administrator FROM account WHERE id=#{owner}")
    boolean admin(long owner);

    @Select("SELECT COUNT(*) FROM login_session WHERE id=#{id} AND owner=#{owner} AND expires_at>CURRENT_TIMESTAMP")
    int active(String id,long owner);

    @Delete("DELETE FROM login_session WHERE refresh_hash=#{hash}")
    void close(String hash);

    @Insert("INSERT INTO login_audit(login,source,result) VALUES(#{login},#{source},#{result})")
    void audit(String login,String source,String result);
}
