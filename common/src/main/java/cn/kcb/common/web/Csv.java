package cn.kcb.common.web;

import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/**
 * 管理端报表导出。统一 UTF-8 BOM + RFC 4180 引号转义，便于 Excel 直接打开。
 */
public final class Csv {
    private Csv() {
    }

    public static ResponseEntity<byte[]> export(String filename, List<String> headers,
                                                List<? extends List<?>> rows) {
        StringBuilder out = new StringBuilder("﻿");
        line(out, headers);
        for (List<?> row : rows) {
            line(out, row);
        }
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(filename, StandardCharsets.UTF_8).build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(out.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static void line(StringBuilder out, List<?> values) {
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) {
                out.append(',');
            }
            Object value = values.get(i);
            String text = value == null ? "" : String.valueOf(value);
            // 防 CSV 公式注入：用户可控制的内容若以公式字符开头，Excel 打开时不应执行。
            if (value instanceof String && !text.isEmpty()
                    && "=+-@\t\r".indexOf(text.charAt(0)) >= 0) {
                text = "'" + text;
            }
            out.append('"').append(text.replace("\"", "\"\"")).append('"');
        }
        out.append("\r\n");
    }
}