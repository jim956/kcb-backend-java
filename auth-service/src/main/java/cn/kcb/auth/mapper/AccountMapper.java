package cn.kcb.auth.mapper;

import cn.kcb.auth.entity.Account;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.springframework.dao.DuplicateKeyException;

@Mapper
public interface AccountMapper extends BaseMapper<Account> {
    default Account byLogin(String login) {
        return selectOne(new LambdaQueryWrapper<Account>()
                .eq(Account::getLogin, login));
    }

    default Boolean admin(long owner) {
        Account account = selectOne(new LambdaQueryWrapper<Account>()
                .select(Account::getAdministrator)
                .eq(Account::getId, owner));
        return account == null ? null : account.getAdministrator();
    }

    default void seed(String login, String name, String hash) {
        if (selectCount(new LambdaQueryWrapper<Account>().eq(Account::getLogin, login)) > 0) {
            return;
        }
        Account account = new Account();
        account.setLogin(login);
        account.setDisplayName(name);
        account.setPasswordHash(hash);
        try {
            insert(account);
        } catch (DuplicateKeyException ignored) {
            // 已存在即保持原账号
        }
    }

    default void bootstrapAdmin(String hash) {
        if (selectCount(new LambdaQueryWrapper<Account>().eq(Account::getLogin, "admin")) > 0) {
            return;
        }
        Account account = new Account();
        account.setLogin("admin");
        account.setDisplayName("管理员");
        account.setPasswordHash(hash);
        account.setAdministrator(true);
        try {
            insert(account);
        } catch (DuplicateKeyException ignored) {
            // 已存在即保持原账号
        }
    }
}