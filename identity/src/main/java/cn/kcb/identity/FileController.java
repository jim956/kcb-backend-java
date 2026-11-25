package cn.kcb.identity;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.core.io.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class FileController {
    private final Sessions sessions;
    private final PrivateFiles files;
    private final FileMapper mapper;
    public FileController(Sessions sessions,PrivateFiles files,FileMapper mapper) {
        this.sessions=sessions;
        this.files=files;
        this.mapper=mapper;
    }
    @GetMapping("/upload-policies/{purpose}")
    PrivateFiles.Policy policy(@RequestHeader("Authorization") String auth,@PathVariable String purpose) {
        sessions.owner(auth);
        return files.policy(purpose);
    }
    @GetMapping("/files")
    List<FileMapper.Stored> list(@RequestHeader("Authorization") String auth) {
        return mapper.list(sessions.owner(auth));
    }
    @PostMapping("/files")
    FileMapper.Stored upload(@RequestHeader("Authorization") String auth,@RequestParam String purpose,
                             @RequestParam String name,@RequestParam MultipartFile file) throws IOException {
        return files.store(sessions.owner(auth),purpose,name,file);
    }
    @GetMapping("/files/{id}")
    ResponseEntity<Resource> read(@RequestHeader("Authorization") String auth,@PathVariable String id) {
        var item=mapper.find(sessions.owner(auth),id);
        if (item==null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).contentLength(item.bytes())
                .header("X-Content-Type-Options","nosniff")
                .header("Content-Disposition",ContentDisposition.attachment()
                        .filename(item.name(),StandardCharsets.UTF_8).build().toString())
                .contentType(MediaType.parseMediaType(item.mediaType()))
                .body(new FileSystemResource(files.path(item)));
    }
}
