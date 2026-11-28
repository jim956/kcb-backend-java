package cn.kcb.knowledge.service;

import cn.kcb.common.api.GraphHit;
import cn.kcb.knowledge.entity.ProjectionEvent;
import java.util.List;
import java.util.Map;

public interface ProjectionService {
    void apply(ProjectionEvent event);

    Map<String, Double> keywords(long owner, List<String> allowed, String question);

    List<GraphHit> related(long owner, String question);

    List<GraphHit> graph(long owner, String teacher);

    void publish() throws Exception;

    void reconcile();
}