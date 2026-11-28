package cn.kcb.file.mapper;

import cn.kcb.file.entity.PrivateFile;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface PrivateFileMapper extends BaseMapper<PrivateFile> {
    default PrivateFile find(long owner, String id) {
        return selectOne(new LambdaQueryWrapper<PrivateFile>()
                .eq(PrivateFile::getOwner, owner)
                .eq(PrivateFile::getId, id));
    }

    default List<PrivateFile> listByOwner(long owner) {
        return selectList(new LambdaQueryWrapper<PrivateFile>()
                .eq(PrivateFile::getOwner, owner)
                .orderByDesc(PrivateFile::getCreatedAt)
                .orderByAsc(PrivateFile::getId));
    }
}