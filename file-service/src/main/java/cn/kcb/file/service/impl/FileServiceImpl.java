package cn.kcb.file.service.impl;

import cn.kcb.file.dto.FilePolicy;
import cn.kcb.file.dto.StoredFile;
import cn.kcb.file.entity.PrivateFile;
import cn.kcb.file.entity.UploadPolicy;
import cn.kcb.file.mapper.PrivateFileMapper;
import cn.kcb.file.service.FileService;
import cn.kcb.file.service.PolicyService;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class FileServiceImpl implements FileService {
    private final PrivateFileMapper files;
    private final PolicyService policies;
    private final FileStorage storage;

    public FileServiceImpl(PrivateFileMapper files, PolicyService policies, FileStorage storage) {
        this.files = files;
        this.policies = policies;
        this.storage = storage;
    }

    @Override
    public FilePolicy policy(String purpose) {
        return policies.policy(purpose);
    }

    @Override
    public List<StoredFile> list(long owner) {
        return files.listByOwner(owner).stream()
                .map(f -> new StoredFile(f.getId(), f.getPurpose(), f.getName(), f.getBytes(), f.getMediaType()))
                .toList();
    }

    @Override
    @Transactional
    public StoredFile store(long owner, String purpose, String name, MultipartFile upload) throws IOException {
        FilePolicy policy = policy(purpose);
        if (name == null || name.isBlank() || name.length() > 255
                || name.matches("(?s).*[\\p{Cntrl}/\\\\].*")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "文件名无效");
        }
        if (!name.contains(".")) {
            throw FileStorage.unsupported();
        }
        String ext = name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        if (!policy.extensions().contains(ext)) {
            throw FileStorage.unsupported();
        }
        if (upload.getSize() > policy.maxBytes()) {
            throw tooLarge(policy.maxBytes());
        }
        Files.createDirectories(storage.root());
        String id = UUID.randomUUID().toString();
        Path target = storage.target(id);
        Files.createFile(target);
        boolean recorded = false;
        try {
            long bytes = 0;
            try (var input = upload.getInputStream(); var output = Files.newOutputStream(target)) {
                byte[] buffer = new byte[8192];
                int count;
                while ((count = input.read(buffer)) != -1) {
                    bytes += count;
                    if (bytes > policy.maxBytes()) {
                        throw tooLarge(policy.maxBytes());
                    }
                    output.write(buffer, 0, count);
                }
            }
            if (bytes == 0) {
                throw FileStorage.unsupported();
            }
            String mime = storage.detect(target, ext);
            UploadPolicy current = policies.lock(purpose);
            if (current == null || !List.of(current.getExtensions().split(",")).contains(ext)) {
                throw FileStorage.unsupported();
            }
            if (bytes > current.getMaxBytes()) {
                throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE,
                        "当前限额 " + current.getMaxBytes() + " 字节");
            }
            PrivateFile file = new PrivateFile();
            file.setId(id);
            file.setOwner(owner);
            file.setPurpose(purpose);
            file.setName(name);
            file.setBytes(bytes);
            file.setMediaType(mime);
            files.insert(file);
            recorded = true;
            return new StoredFile(id, purpose, name, bytes, mime);
        } finally {
            if (!recorded) {
                Files.deleteIfExists(target);
            }
        }
    }

    @Override
    public PrivateFile find(long owner, String id) {
        return files.find(owner, id);
    }

    @Override
    public Path path(PrivateFile file) {
        return storage.path(file);
    }

    private static ResponseStatusException tooLarge(long maxBytes) {
        return new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "当前限额 " + maxBytes + " 字节");
    }
}