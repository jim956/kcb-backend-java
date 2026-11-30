package cn.kcb.assistant.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface AdminAssistantService {
    List<Map<String, Object>> rooms(Long owner, String query, int offset, int limit);

    List<Map<String, Object>> exportRooms(Long owner);

    Map<String, Object> room(String id);

    List<Map<String, Object>> messages(String room, int limit);

    List<Map<String, Object>> branches(String room);

    void deleteRoom(String id);

    Map<String, Object> batchDeleteRooms(List<String> ids);

    List<Map<String, Object>> runs(Long owner, String state, int offset, int limit);

    List<Map<String, Object>> exportRuns(Long owner);

    void cancelRun(String id);

    List<Map<String, Object>> usage(Long owner, LocalDate day, int offset, int limit);

    Map<String, Object> usageSummary(Long owner);

    List<Map<String, Object>> exportUsage(Long owner);
}