package cn.kcb.file.service.impl;

import cn.kcb.file.entity.PrivateFile;
import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipFile;
import org.apache.tika.Tika;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class FileStorage {
    private final Path root;
    private final Tika detector = new Tika();

    public FileStorage(@Value("${kcb.files}") String directory) {
        this.root = Path.of(directory).toAbsolutePath().normalize();
    }

    public Path root() {
        return root;
    }

    public Path target(String id) {
        return root.resolve(id);
    }

    public Path path(PrivateFile file) {
        return root.resolve(file.getId());
    }

    public String detect(Path path, String ext) throws IOException {
        if (ext.equals("txt") || ext.equals("csv")) {
            try (var reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                char[] buffer = new char[4096];
                int count;
                while ((count = reader.read(buffer)) != -1) {
                    for (int i = 0; i < count; i++) {
                        if (Character.isISOControl(buffer[i]) && !Character.isWhitespace(buffer[i])) {
                            throw unsupported();
                        }
                    }
                }
            } catch (CharacterCodingException e) {
                throw unsupported();
            }
            return ext.equals("txt") ? "text/plain" : "text/csv";
        }
        if (ext.equals("xlsx")) {
            try (var zip = new ZipFile(path.toFile())) {
                var types = zip.getEntry("[Content_Types].xml");
                if (types == null || types.getSize() > 262144 || zip.getEntry("xl/workbook.xml") == null) {
                    throw unsupported();
                }
                try (var in = zip.getInputStream(types)) {
                    String xml = new String(in.readNBytes(262145), StandardCharsets.UTF_8);
                    if (!xml.contains("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml")) {
                        throw unsupported();
                    }
                }
            } catch (java.util.zip.ZipException e) {
                throw unsupported();
            }
            return "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
        }
        String actual;
        try (var in = Files.newInputStream(path)) {
            actual = detector.detect(in);
        }
        String expected = switch (ext) {
            case "png" -> "image/png";
            case "jpg", "jpeg" -> "image/jpeg";
            case "pdf" -> "application/pdf";
            default -> throw unsupported();
        };
        if (!expected.equals(actual)) {
            throw unsupported();
        }
        return actual;
    }

    static ResponseStatusException unsupported() {
        return new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "文件内容或扩展名与用途不符");
    }
}