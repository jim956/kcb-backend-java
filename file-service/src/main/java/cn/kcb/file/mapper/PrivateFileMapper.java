package cn.kcb.file.mapper;

import cn.kcb.file.entity.PrivateFile;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface PrivateFileMapper extends BaseMapper<PrivateFile> {
    @Select("SELECT id,owner,purpose,name,bytes,media_type,created_at FROM private_file "
            + "WHERE owner=#{owner} AND id=#{id}")
    PrivateFile find(@Param("owner") long owner, @Param("id") String id);

    @Select("SELECT id,owner,purpose,name,bytes,media_type,created_at FROM private_file "
            + "WHERE owner=#{owner} ORDER BY created_at DESC,id")
    List<PrivateFile> listByOwner(@Param("owner") long owner);
}