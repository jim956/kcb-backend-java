package cn.kcb.auth.mapper;

import cn.kcb.auth.entity.LoginSession;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface LoginSessionMapper extends BaseMapper<LoginSession> {
    default void open(String id, long owner, String hash) {
        LoginSession session = new LoginSession();
        session.setId(id);
        session.setOwner(owner);
        session.setRefreshHash(hash);
        session.setExpiresAt(LocalDateTime.now().plusDays(30));
        insert(session);
    }

    default LoginSession lock(String hash) {
        return selectOne(new LambdaQueryWrapper<LoginSession>()
                .eq(LoginSession::getRefreshHash, hash)
                .gt(LoginSession::getExpiresAt, LocalDateTime.now())
                .last("FOR UPDATE"));
    }

    default void rotate(String id, String hash) {
        update(null, new LambdaUpdateWrapper<LoginSession>()
                .eq(LoginSession::getId, id)
                .set(LoginSession::getRefreshHash, hash));
    }

    default int active(String id, long owner) {
        return selectCount(new LambdaQueryWrapper<LoginSession>()
                .eq(LoginSession::getId, id)
                .eq(LoginSession::getOwner, owner)
                .gt(LoginSession::getExpiresAt, LocalDateTime.now())).intValue();
    }

    default void close(String hash) {
        delete(new LambdaQueryWrapper<LoginSession>()
                .eq(LoginSession::getRefreshHash, hash));
    }
}