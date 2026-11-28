package cn.kcb.file.service.impl;

import cn.kcb.file.dto.FilePolicy;
import cn.kcb.file.entity.PolicyAudit;
import cn.kcb.file.entity.UploadPolicy;
import cn.kcb.file.mapper.PolicyAuditMapper;
import cn.kcb.file.mapper.UploadPolicyMapper;
import cn.kcb.file.service.PolicyService;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PolicyServiceImpl implements PolicyService {
    private final UploadPolicyMapper policies;
    private final PolicyAuditMapper audits;
    private final ObjectMapper json;

    public PolicyServiceImpl(UploadPolicyMapper policies, PolicyAuditMapper audits, ObjectMapper json) {
        this.policies = policies;
        this.audits = audits;
        this.json = json;
    }

    @Override
    public FilePolicy policy(String purpose) {
        UploadPolicy policy = policies.selectById(purpose);
        if (policy == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "未知文件用途");
        }
        return new FilePolicy(purpose, policy.getMaxBytes(),
                List.of(policy.getExtensions().split(",")), policy.getVersion());
    }

    @Override
    public UploadPolicy lock(String purpose) {
        return policies.lock(purpose);
    }

    @Override
    public List<Map<String, Object>> list() {
        return policies.selectMaps(new QueryWrapper<UploadPolicy>().orderByAsc("purpose"));
    }

    @Override
    @Transactional
    public void update(long operatorId, String purpose, long maxBytes, long version) {
        if (maxBytes < 1 || maxBytes > 67108864) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "限额需在 1–67108864 字节内");
        }
        UploadPolicy before = policies.selectById(purpose);
        if (before == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        int changed = policies.update(null, new LambdaUpdateWrapper<UploadPolicy>()
                .eq(UploadPolicy::getPurpose, purpose)
                .eq(UploadPolicy::getVersion, version)
                .set(UploadPolicy::getMaxBytes, maxBytes)
                .setSql("version=version+1"));
        if (changed != 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
        UploadPolicy after = policies.selectById(purpose);
        PolicyAudit audit = new PolicyAudit();
        audit.setOperatorId(operatorId);
        audit.setPurpose(purpose);
        try {
            audit.setOldValue(json.writeValueAsString(before));
            audit.setNewValue(json.writeValueAsString(after));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        audits.insert(audit);
    }

    @Override
    public List<Map<String, Object>> audit(int offset) {
        return audits.page(Math.max(0, offset));
    }

    static String extension(String name) {
        return name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
    }
}