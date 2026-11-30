package cn.kcb.file.service;

import cn.kcb.file.entity.PrivateFile;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

public interface AdminFileService {
    List<Map<String, Object>> files(Long owner, String purpose, String query, int offset, int limit);

    List<Map<String, Object>> export(Long owner, String purpose, String query);

    Map<String, Object> detail(String id);

    PrivateFile file(String id);

    Path path(PrivateFile file);

    void delete(String id);

    Map<String, Object> batchDelete(List<String> ids);

    Map<String, Object> stats(Long owner);
}