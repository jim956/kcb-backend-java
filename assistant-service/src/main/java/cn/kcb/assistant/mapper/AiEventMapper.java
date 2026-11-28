package cn.kcb.assistant.mapper;

import cn.kcb.assistant.entity.AiEventEntity;
import cn.kcb.assistant.entity.AiEventView;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface AiEventMapper extends BaseMapper<AiEventEntity> {
    default long nextSeq(String run) {
        List<Object> values = selectObjs(new QueryWrapper<AiEventEntity>()
                .select("COALESCE(MAX(seq),0)+1")
                .eq("run_id", run));
        return values.isEmpty() ? 1L : ((Number) values.get(0)).longValue();
    }

    default void insert(String run, long seq, String type, String body) {
        AiEventEntity event = new AiEventEntity();
        event.setRunId(run);
        event.setSeq(seq);
        event.setType(type);
        event.setBody(body);
        insert(event);
    }

    default List<AiEventView> events(String run, long after) {
        List<Map<String, Object>> rows = selectMaps(new QueryWrapper<AiEventEntity>()
                .select("seq", "type", "body", "CAST(created AS CHAR) AS time")
                .eq("run_id", run)
                .gt("seq", after)
                .orderByAsc("seq")
                .last("LIMIT 100"));
        return rows.stream()
                .map(row -> {
                    AiEventView view = new AiEventView();
                    view.setSeq(((Number) row.get("seq")).longValue());
                    view.setType((String) row.get("type"));
                    view.setBody((String) row.get("body"));
                    view.setTime((String) row.get("time"));
                    return view;
                })
                .toList();
    }

    default void purgeEvents() {
        delete(new QueryWrapper<AiEventEntity>()
                .apply("run_id IN (SELECT id FROM ai_run WHERE state <> 'running' "
                        + "AND updated < CURRENT_TIMESTAMP - INTERVAL 7 DAY)"));
    }
}