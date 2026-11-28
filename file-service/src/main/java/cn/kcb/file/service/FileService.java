package cn.kcb.file.service;

import cn.kcb.file.dto.FilePolicy;
import cn.kcb.file.dto.StoredFile;
import cn.kcb.file.entity.PrivateFile;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import org.springframework.web.multipart.MultipartFile;

public interface FileService {
    FilePolicy policy(String purpose);

    List<StoredFile> list(long owner);

    StoredFile store(long owner, String purpose, String name, MultipartFile upload) throws IOException;

    PrivateFile find(long owner, String id);

    Path path(PrivateFile file);
}