package cn.kcb.timetable.mapper;

import cn.kcb.timetable.entity.SlotEntity;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface SlotMapper extends BaseMapper<SlotEntity> {
    default List<SlotEntity> selectByTerm(long term) {
        return selectList(new LambdaQueryWrapper<SlotEntity>()
                .eq(SlotEntity::getTermId, term)
                .orderByAsc(SlotEntity::getNumber));
    }

    default int deleteByTerm(long term) {
        return delete(new LambdaQueryWrapper<SlotEntity>()
                .eq(SlotEntity::getTermId, term));
    }
}