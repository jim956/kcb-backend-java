package cn.kcb.file.service.impl;

import cn.kcb.file.entity.PrivateFile;
import cn.kcb.file.mapper.PrivateFileMapper;
import cn.kcb.file.service.AdminFileService;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class AdminFileServiceImpl implements AdminFileService {
    private static final int MAX_PAGE = 500;
    private final PrivateFileMapper files;
    private final FileStorage storage;

    @Override
    public List<Map<String, Object>> files(Long owner, String purpose, String query,
                                           int offset, int limit) {
        return files.page(owner, purpose, query, Math.max(0, offset), page(limit));
    }

    @Override
    public List<Map<String, Object>> export(Long owner, String purpose, String query) {
        return files.exportRows(owner, purpose, query);
    }

    @Override
    public Map<String, Object> detail(String id) {
        return view(required(id));
    }

    @Override
    public PrivateFile file(String id) {
        PrivateFile item = required(id);
        if (!Files.exists(storage.path(item))) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "文件内容不存在");
        }
        return item;
    }

    @Override
    public Path path(PrivateFile file) {
        return storage.path(file);
    }

    @Override
    @Transactional
    public void delete(String id) {
        PrivateFile item = required(id);
        files.deleteById(id);
        try {
            Files.deleteIfExists(storage.path(item));
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "删除文件失败");
        }
    }

    @Override
    @Transactional
    public Map<String, Object> batchDelete(List<String> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择文件");
        }
        if (ids.size() > 200) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "单次最多删除 200 个文件");
        }
        List<String> deleted = new ArrayList<>();
        List<Map<String, String>> skipped = new ArrayList<>();
        for (String id : ids) {
            if (id == null || id.isBlank() || files.findAny(id) == null) {
                skipped.add(Map.of("id", Objects.toString(id, ""), "reason", "文件不存在"));
                continue;
            }
            try {
                delete(id);
                deleted.add(id);
            } catch (ResponseStatusException e) {
                skipped.add(Map.of("id", id,
                        "reason", Objects.toString(e.getReason(), "删除失败")));
            }
        }
        return Map.of("deleted", deleted, "skipped", skipped);
    }

    @Override
    public Map<String, Object> stats(Long owner) {
        List<Map<String, Object>> purposes = files.stats(owner);
        long count = 0;
        long bytes = 0;
        for (Map<String, Object> row : purposes) {
            count += ((Number) row.get("files")).longValue();
            bytes += ((Number) row.get("bytes")).longValue();
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("files", count);
        result.put("bytes", bytes);
        result.put("purposes", purposes);
        return result;
    }

    private PrivateFile required(String id) {
        PrivateFile item = id == null ? null : files.findAny(id);
        if (item == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "文件不存在");
        }
        return item;
    }

    private Map<String, Object> view(PrivateFile file) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", file.getId());
        view.put("owner", file.getOwner());
        view.put("purpose", file.getPurpose());
        view.put("name", file.getName());
        view.put("bytes", file.getBytes());
        view.put("mediaType", file.getMediaType());
        view.put("createdAt", file.getCreatedAt());
        return view;
    }

    private static int page(int limit) {
        return Math.min(MAX_PAGE, Math.max(1, limit <= 0 ? 100 : limit));
    }
}