package cn.kcb.file.mapper;

import cn.kcb.file.entity.UploadPolicy;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface UploadPolicyMapper extends BaseMapper<UploadPolicy> {
    default UploadPolicy lock(String purpose) {
        return selectOne(new LambdaQueryWrapper<UploadPolicy>()
                .eq(UploadPolicy::getPurpose, purpose)
                .last("FOR SHARE"));
    }
}