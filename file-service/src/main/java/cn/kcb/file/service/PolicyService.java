package cn.kcb.file.service;

import cn.kcb.file.dto.FilePolicy;
import cn.kcb.file.entity.UploadPolicy;
import java.util.List;
import java.util.Map;

public interface PolicyService {
    FilePolicy policy(String purpose);

    UploadPolicy lock(String purpose);

    List<Map<String, Object>> list();

    void update(long operatorId, String purpose, long maxBytes, long version);

    List<Map<String, Object>> audit(int offset);

    List<Map<String, Object>> auditExport();
}