package cn.kcb.timetable.service;

import cn.kcb.timetable.dto.ConfirmImport;
import cn.kcb.timetable.dto.CreateImport;
import cn.kcb.timetable.dto.EditImport;
import cn.kcb.timetable.dto.ImportPreview;
import java.util.List;
import java.util.Map;

public interface ImportService {
    String create(long owner, String authorization, CreateImport command);

    List<String> history(long owner);

    ImportPreview preview(long owner, String id);

    void edit(long owner, String id, EditImport edit);

    ImportPreview confirm(long owner, String id, ConfirmImport command);

    void transition(long owner, String id, boolean cancel);

    void parse(String id) throws Exception;

    void fail(String id, String message);

    List<Map<String, Object>> tasks(String state, int offset);

    void retry(long operatorId, String id);

    Map<String, Object> retryBatch(long operatorId, List<String> ids);

    List<Map<String, Object>> exportTasks(String state);
}