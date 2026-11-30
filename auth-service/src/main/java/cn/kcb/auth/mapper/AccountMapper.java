package cn.kcb.auth.mapper;

import cn.kcb.auth.entity.Account;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import java.util.Map;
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

    default List<Map<String, Object>> page(String query, Boolean disabled, Boolean administrator,
                                           int offset, int limit) {
        return selectMaps(adminQuery(query, disabled, administrator)
                .select("id", "login", "display_name", "administrator", "disabled", "created_at")
                .orderByAsc("id")
                .last("LIMIT " + limit + " OFFSET " + offset));
    }

    default List<Map<String, Object>> export(String query, Boolean disabled, Boolean administrator) {
        return selectMaps(adminQuery(query, disabled, administrator)
                .select("id", "login", "display_name", "administrator", "disabled", "created_at")
                .orderByAsc("id"));
    }

    private QueryWrapper<Account> adminQuery(String query, Boolean disabled, Boolean administrator) {
        String keyword = query == null ? "" : query.strip();
        return new QueryWrapper<Account>()
                .and(!keyword.isEmpty(), w -> w.like("login", keyword)
                        .or().like("display_name", keyword))
                .eq(disabled != null, "disabled", disabled)
                .eq(administrator != null, "administrator", administrator);
    }

    default Account byId(long id) {
        return selectById(id);
    }

    default int setDisabled(long id, boolean disabled) {
        return update(null, new LambdaUpdateWrapper<Account>()
                .eq(Account::getId, id)
                .set(Account::getDisabled, disabled));
    }

    default int setAdministrator(long id, boolean administrator) {
        return update(null, new LambdaUpdateWrapper<Account>()
                .eq(Account::getId, id)
                .set(Account::getAdministrator, administrator));
    }

    default int setDisplayName(long id, String displayName) {
        return update(null, new LambdaUpdateWrapper<Account>()
                .eq(Account::getId, id)
                .set(Account::getDisplayName, displayName));
    }

    default int setPassword(long id, String passwordHash) {
        return update(null, new LambdaUpdateWrapper<Account>()
                .eq(Account::getId, id)
                .set(Account::getPasswordHash, passwordHash));
    }

    default long activeAdministrators() {
        return selectCount(new LambdaQueryWrapper<Account>()
                .eq(Account::getAdministrator, true)
                .eq(Account::getDisabled, false));
    }
}