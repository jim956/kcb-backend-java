package cn.kcb.file.mapper;

import cn.kcb.file.entity.UploadPolicy;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface UploadPolicyMapper extends BaseMapper<UploadPolicy> {
    @Select("SELECT purpose,max_bytes,extensions,version FROM upload_policy "
            + "WHERE purpose=#{purpose} FOR SHARE")
    UploadPolicy lock(@Param("purpose") String purpose);
}