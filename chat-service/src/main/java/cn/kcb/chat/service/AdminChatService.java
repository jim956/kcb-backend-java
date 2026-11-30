package cn.kcb.chat.service;

import java.util.List;
import java.util.Map;

public interface AdminChatService {
    List<Map<String, Object>> archives(Long owner, String state, String query,
                                       int offset, int limit);

    List<Map<String, Object>> exportArchives(Long owner, String state);

    Map<String, Object> archive(String id);

    List<Map<String, Object>> archiveRows(String id, int offset, int limit);

    List<Map<String, Object>> exportArchiveRows(String id);

    void deleteArchive(String id);

    Map<String, Object> batchDeleteArchives(List<String> ids);

    List<Map<String, Object>> conversations(int limit);

    List<Map<String, Object>> messages(String conversation, long after, int limit);

    List<Map<String, Object>> exportMessages(String conversation);

    void deleteMessage(String conversation, long seq);

    Map<String, Object> batchDeleteMessages(String conversation, List<Long> seqs);

    Map<String, Object> stats();
}