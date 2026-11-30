package cn.kcb.auth.mapper;

import cn.kcb.auth.entity.LoginGuardConfigEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface LoginGuardConfigMapper extends BaseMapper<LoginGuardConfigEntity> {
    default LoginGuardConfigEntity current() {
        return selectById(1);
    }
}