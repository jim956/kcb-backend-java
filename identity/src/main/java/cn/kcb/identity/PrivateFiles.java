package cn.kcb.identity;

import java.io.*;
import java.nio.charset.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.ZipFile;
import org.apache.tika.Tika;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PrivateFiles {
    record Policy(String purpose,long maxBytes,List<String> extensions,long version) {}
    private final Path root;
    private final FileMapper files;
    private final org.springframework.transaction.support.TransactionTemplate transactions;
    private final Tika detector = new Tika();

    public PrivateFiles(@Value("${kcb.files}") String directory,FileMapper files,
                        org.springframework.transaction.support.TransactionTemplate transactions) {
        this.root=Path.of(directory).toAbsolutePath().normalize();
        this.files=files;
        this.transactions=transactions;
    }

    Policy policy(String purpose) {
        var policy=files.policy(purpose);
        if (policy==null) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"未知文件用途");
        return new Policy(purpose,policy.maxBytes(),List.of(policy.extensions().split(",")),policy.version());
    }

    FileMapper.Stored store(long owner,String purpose,String name,MultipartFile upload) throws IOException {
        var policy=policy(purpose);
        if (name == null || name.isBlank() || name.length()>255 || name.matches("(?s).*[\\p{Cntrl}/\\\\].*"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"文件名无效");
        String ext=name.substring(name.lastIndexOf('.')+1).toLowerCase(Locale.ROOT);
        if (!name.contains(".") || !policy.extensions().contains(ext)) throw unsupported();
        if (upload.getSize()>policy.maxBytes()) throw tooLarge(policy);
        Files.createDirectories(root);
        String id=UUID.randomUUID().toString();
        Path target=root.resolve(id);
        Files.createFile(target);
        boolean recorded=false;
        try {
            long bytes=0;
            try (var input=upload.getInputStream(); var output=Files.newOutputStream(target)) {
                byte[] buffer=new byte[8192];
                int count;
                while ((count=input.read(buffer))!=-1) {
                    bytes+=count;
                    if (bytes>policy.maxBytes()) throw tooLarge(policy);
                    output.write(buffer,0,count);
                }
            }
            if (bytes==0) throw unsupported();
            String mime=detect(target,ext);
            var file=new FileMapper.Stored(id,purpose,name,bytes,mime);
            transactions.executeWithoutResult(status -> {
                var current=files.lockPolicy(purpose);
                if(current==null || !List.of(current.extensions().split(",")).contains(ext)) throw unsupported();
                if(file.bytes()>current.maxBytes()) throw new ResponseStatusException(
                        HttpStatus.PAYLOAD_TOO_LARGE,"当前限额 "+current.maxBytes()+" 字节");
                files.insert(owner,file);
            });
            recorded=true;
            return file;
        } finally {
            if (!recorded) Files.deleteIfExists(target);
        }
    }

    private String detect(Path path,String ext) throws IOException {
        if (ext.equals("txt") || ext.equals("csv")) {
            try (var reader=Files.newBufferedReader(path,StandardCharsets.UTF_8)) {
                char[] buffer=new char[4096];
                int count;
                while ((count=reader.read(buffer))!=-1)
                    for (int i=0;i<count;i++)
                        if (Character.isISOControl(buffer[i]) && !Character.isWhitespace(buffer[i])) throw unsupported();
            } catch (CharacterCodingException e) { throw unsupported(); }
            return ext.equals("txt") ? "text/plain" : "text/csv";
        }
        if (ext.equals("xlsx")) {
            try (var zip=new ZipFile(path.toFile())) {
                var types=zip.getEntry("[Content_Types].xml");
                if (types==null || types.getSize()>262144 || zip.getEntry("xl/workbook.xml")==null) throw unsupported();
                try (var in=zip.getInputStream(types)) {
                    String xml=new String(in.readNBytes(262145),StandardCharsets.UTF_8);
                    if (!xml.contains("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"))
                        throw unsupported();
                }
            } catch (java.util.zip.ZipException e) { throw unsupported(); }
            return "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
        }
        String actual;
        try (var in=Files.newInputStream(path)) { actual=detector.detect(in); }
        String expected=switch(ext) {
            case "png" -> "image/png";
            case "jpg","jpeg" -> "image/jpeg";
            case "pdf" -> "application/pdf";
            default -> throw unsupported();
        };
        if (!expected.equals(actual)) throw unsupported();
        return actual;
    }

    Path path(FileMapper.Stored file) { return root.resolve(file.id()); }
    private static ResponseStatusException unsupported() {
        return new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE,"文件内容或扩展名与用途不符");
    }
    private static ResponseStatusException tooLarge(Policy p) {
        return new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE,"当前限额 "+p.maxBytes()+" 字节");
    }
}
