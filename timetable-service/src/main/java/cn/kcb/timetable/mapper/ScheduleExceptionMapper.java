package cn.kcb.timetable.mapper;

import cn.kcb.timetable.entity.ExceptionView;
import cn.kcb.timetable.entity.ScheduleExceptionEntity;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.time.LocalDate;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.springframework.dao.DuplicateKeyException;

@Mapper
public interface ScheduleExceptionMapper extends BaseMapper<ScheduleExceptionEntity> {
    default void upsert(long ruleId, LocalDate originalDate, LocalDate targetDate,
                        Integer firstSlot, Integer lastSlot) {
        ScheduleExceptionEntity existing = selectOne(new LambdaQueryWrapper<ScheduleExceptionEntity>()
                .eq(ScheduleExceptionEntity::getRuleId, ruleId)
                .eq(ScheduleExceptionEntity::getOriginalDate, originalDate));
        if (existing == null) {
            ScheduleExceptionEntity row = new ScheduleExceptionEntity();
            row.setRuleId(ruleId);
            row.setOriginalDate(originalDate);
            row.setTargetDate(targetDate);
            row.setFirstSlot(firstSlot);
            row.setLastSlot(lastSlot);
            try {
                insert(row);
                return;
            } catch (DuplicateKeyException ignored) {
                // 并发写入时回退为更新
            }
        }
        update(null, new LambdaUpdateWrapper<ScheduleExceptionEntity>()
                .eq(ScheduleExceptionEntity::getRuleId, ruleId)
                .eq(ScheduleExceptionEntity::getOriginalDate, originalDate)
                .set(ScheduleExceptionEntity::getTargetDate, targetDate)
                .set(ScheduleExceptionEntity::getFirstSlot, firstSlot)
                .set(ScheduleExceptionEntity::getLastSlot, lastSlot));
    }

    default List<ExceptionView> selectByTerm(long term) {
        return selectList(new LambdaQueryWrapper<ScheduleExceptionEntity>()
                .apply("rule_id IN (SELECT id FROM course_rule WHERE term_id = {0})", term))
                .stream().map(ScheduleExceptionMapper::view).toList();
    }

    default List<ExceptionView> selectByRule(long rule) {
        return selectList(new LambdaQueryWrapper<ScheduleExceptionEntity>()
                .eq(ScheduleExceptionEntity::getRuleId, rule)
                .orderByAsc(ScheduleExceptionEntity::getOriginalDate))
                .stream().map(ScheduleExceptionMapper::view).toList();
    }

    default int delete(long rule, LocalDate date) {
        return delete(new LambdaQueryWrapper<ScheduleExceptionEntity>()
                .eq(ScheduleExceptionEntity::getRuleId, rule)
                .eq(ScheduleExceptionEntity::getOriginalDate, date));
    }

    private static ExceptionView view(ScheduleExceptionEntity entity) {
        ExceptionView view = new ExceptionView();
        view.setRuleId(entity.getRuleId());
        view.setOriginalDate(entity.getOriginalDate());
        view.setTargetDate(entity.getTargetDate());
        view.setFirstSlot(entity.getFirstSlot());
        view.setLastSlot(entity.getLastSlot());
        return view;
    }
}