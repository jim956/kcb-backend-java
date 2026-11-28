package cn.kcb.timetable.util;

import cn.kcb.common.api.Rule;
import cn.kcb.timetable.dto.ImportRow;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.stereotype.Component;

@Component
public class ImportParser {
    private static final List<String> HEAD = List.of("课程名", "星期", "开始节", "结束节", "周次", "地点");
    private static final DataFormatter FORMAT = new DataFormatter(Locale.CHINA);
    private static final Pattern DAY = Pattern.compile("(?:星期|周)([一二三四五六日天1-7])");
    private static final Pattern PERIOD = Pattern.compile("第?(\\d+)(?:[-~至](\\d+))?节");
    private static final Pattern WEEKS = Pattern.compile("([0-9,，、~至-]+)周([单双]?)");

    public List<ImportRow> parse(byte[] data, String format) throws Exception {
        if (format.equals("ocr")) {
            return ocr(data);
        }
        try (Workbook book = WorkbookFactory.create(new ByteArrayInputStream(data))) {
            Sheet sheet = book.getSheetAt(0);
            if (sheet.getLastRowNum() > 2000) {
                throw new IOException("工作表超过 2000 行");
            }
            if (format.equals("grid")) {
                return grid(sheet);
            }
            var result = new ArrayList<ImportRow>();
            var header = sheet.getRow(sheet.getFirstRowNum());
            if (header == null) {
                throw new IOException("空表格");
            }
            List<String> names = new ArrayList<>();
            for (int i = 0; i < header.getLastCellNum(); i++) {
                names.add(cell(header, i));
            }
            if (!names.containsAll(HEAD)) {
                throw new IOException("缺少模板表头：" + String.join("、", HEAD));
            }
            for (int i = header.getRowNum() + 1; i <= sheet.getLastRowNum(); i++) {
                var row = sheet.getRow(i);
                var values = HEAD.stream().map(h -> cell(row, names.indexOf(h))).toList();
                if (values.stream().allMatch(String::isBlank)) {
                    continue;
                }
                result.add(new ImportRow(i + 1, values.get(0), values.get(1), values.get(2),
                        values.get(3), values.get(4), values.get(5), false, "", ""));
            }
            return result;
        }
    }

    private static String cell(org.apache.poi.ss.usermodel.Row row, int col) {
        if (row == null || row.getCell(col) == null) {
            return "";
        }
        synchronized (FORMAT) {
            return FORMAT.formatCellValue(row.getCell(col)).strip();
        }
    }

    private static int weekday(String text) {
        Matcher matcher = DAY.matcher(text);
        if (!matcher.find()) {
            return 0;
        }
        String day = matcher.group(1);
        if (Character.isDigit(day.charAt(0))) {
            return Integer.parseInt(day);
        }
        return day.equals("天") ? 7 : "一二三四五六日".indexOf(day) + 1;
    }

    private static ImportRow candidate(int source, String text, int day, String first,
                                       String last, String evidence) {
        String[] parts = text.strip().split("[\\n|；;]+");
        Matcher weeks = WEEKS.matcher(text);
        String value = weeks.find() ? weeks.group(1) + weeks.group(2) : "";
        return new ImportRow(source, parts[0], day == 0 ? "" : String.valueOf(day), first, last,
                value, parts.length > 2 ? parts[parts.length - 1] : "", false, evidence, "");
    }

    private List<ImportRow> grid(Sheet sheet) {
        List<ImportRow> result = new ArrayList<>();
        var header = sheet.getRow(sheet.getFirstRowNum());
        if (header == null) {
            return result;
        }
        for (int i = header.getRowNum() + 1; i <= sheet.getLastRowNum(); i++) {
            var row = sheet.getRow(i);
            if (row == null) {
                continue;
            }
            String period = cell(row, 0).replaceAll("\\D", "");
            for (int j = 1; j < Math.min(row.getLastCellNum(), 16); j++) {
                String value = cell(row, j);
                if (value.isBlank()) {
                    continue;
                }
                String last = period;
                for (var region : sheet.getMergedRegions()) {
                    if (region.getFirstRow() == i && region.getFirstColumn() == j) {
                        last = cell(sheet.getRow(region.getLastRow()), 0).replaceAll("\\D", "");
                    }
                }
                result.add(candidate(i + 1, value, weekday(cell(header, j)), period, last, value));
            }
        }
        return result;
    }

    private record Word(int x, int y, int width, int height, String value) {
    }

    private List<ImportRow> ocr(byte[] data) throws Exception {
        Path dir = Files.createTempDirectory("kcb-ocr-");
        Path image = dir.resolve("input");
        Path base = dir.resolve("result");
        Path tsv = dir.resolve("result.tsv");
        Process process = null;
        try {
            Files.write(image, data);
            process = new ProcessBuilder("tesseract", image.toString(), base.toString(),
                    "-l", "chi_sim+eng", "tsv")
                    .redirectError(ProcessBuilder.Redirect.DISCARD)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
            if (!process.waitFor(60, TimeUnit.SECONDS) || process.exitValue() != 0) {
                throw new IOException("OCR 超时或失败");
            }
            Map<String, List<Word>> lines = new LinkedHashMap<>();
            try (var reader = Files.newBufferedReader(tsv, StandardCharsets.UTF_8)) {
                String line;
                while ((line = reader.readLine()) != null) {
                    String[] columns = line.split("\t", 12);
                    if (columns.length != 12 || !columns[0].equals("5") || columns[11].isBlank()) {
                        continue;
                    }
                    var word = new Word(Integer.parseInt(columns[6]), Integer.parseInt(columns[7]),
                            Integer.parseInt(columns[8]), Integer.parseInt(columns[9]), columns[11]);
                    lines.computeIfAbsent(String.join(".", Arrays.copyOfRange(columns, 1, 5)),
                            k -> new ArrayList<>()).add(word);
                }
            }
            List<Word> segments = new ArrayList<>();
            for (var words : lines.values()) {
                StringBuilder text = new StringBuilder();
                Word begin = null;
                Word previous = null;
                for (var word : words) {
                    if (previous != null && word.x() - previous.x() - previous.width() > word.height() * 2) {
                        segments.add(new Word(begin.x(), begin.y(),
                                previous.x() + previous.width() - begin.x(), begin.height(), text.toString()));
                        begin = null;
                        text.setLength(0);
                    }
                    if (begin == null) {
                        begin = word;
                    }
                    text.append(word.value());
                    previous = word;
                }
                if (begin != null) {
                    segments.add(new Word(begin.x(), begin.y(),
                            previous.x() + previous.width() - begin.x(), begin.height(), text.toString()));
                }
            }
            return screenshotRows(segments, image);
        } finally {
            if (process != null && process.isAlive()) {
                process.destroyForcibly().waitFor();
            }
            Files.deleteIfExists(tsv);
            Files.deleteIfExists(image);
            Files.deleteIfExists(dir);
        }
    }

    private record Cell(int weekday, int first, int last, int fallback) {
    }

    private static List<ImportRow> screenshotRows(List<Word> segments, Path image) throws IOException {
        Map<Integer, Integer> columns = new TreeMap<>();
        Map<Integer, Integer> periods = new TreeMap<>();
        List<Word> content = new ArrayList<>();
        for (var word : segments) {
            var section = PERIOD.matcher(word.value());
            if (DAY.matcher(word.value()).matches()) {
                columns.put(word.x() + word.width() / 2, weekday(word.value()));
            } else if (section.matches()) {
                periods.put(word.y() + word.height() / 2, Integer.parseInt(section.group(1)));
            } else if (!Set.of("节次", "时间", "星期").contains(word.value())) {
                content.add(word);
            }
        }
        content.sort(Comparator.comparingInt(Word::y).thenComparingInt(Word::x));
        var bitmap = readGrid(image);
        Map<Cell, List<Word>> cells = new LinkedHashMap<>();
        Map<Integer, List<Integer>> separators = new LinkedHashMap<>();
        int sequence = 0;
        for (var word : content) {
            int x = word.x() + word.width() / 2;
            int y = word.y() + word.height() / 2;
            int day = nearest(columns, x);
            int first = nearest(periods, y);
            int last = 0;
            if (bitmap != null && day != 0 && first != 0) {
                List<Integer> borders = separators.computeIfAbsent(day,
                        k -> horizontalBorders(bitmap, columns, k));
                Integer top = null;
                Integer bottom = null;
                for (int border : borders) {
                    if (border < y) {
                        top = border;
                    } else {
                        bottom = border;
                        break;
                    }
                }
                if (top != null && bottom != null) {
                    List<Integer> covered = new ArrayList<>();
                    for (var row : periods.entrySet()) {
                        if (row.getKey() > top && row.getKey() < bottom) {
                            covered.add(row.getValue());
                        }
                    }
                    if (!covered.isEmpty()) {
                        first = Collections.min(covered);
                        last = Collections.max(covered);
                    }
                }
            }
            var cell = new Cell(day, first, last, day == 0 || first == 0 ? ++sequence : 0);
            cells.computeIfAbsent(cell, k -> new ArrayList<>()).add(word);
        }
        List<ImportRow> result = new ArrayList<>();
        for (var entry : cells.entrySet()) {
            var cell = entry.getKey();
            var lines = entry.getValue();
            String text = String.join("\n", lines.stream().map(Word::value).toList());
            String evidence = String.join("\n", lines.stream()
                    .map(w -> w.value() + " · x=" + w.x() + " y=" + w.y()
                            + " w=" + w.width() + " h=" + w.height()).toList());
            result.add(candidate(result.size() + 1, text, cell.weekday(),
                    cell.first() == 0 ? "" : String.valueOf(cell.first()),
                    cell.last() == 0 ? "" : String.valueOf(cell.last()), evidence));
        }
        return result;
    }

    private static java.awt.image.BufferedImage readGrid(Path path) throws IOException {
        try (var stream = javax.imageio.ImageIO.createImageInputStream(path.toFile())) {
            var readers = javax.imageio.ImageIO.getImageReaders(stream);
            if (!readers.hasNext()) {
                return null;
            }
            var reader = readers.next();
            try {
                reader.setInput(stream);
                if ((long) reader.getWidth(0) * reader.getHeight(0) > 16000000) {
                    return null;
                }
                return reader.read(0);
            } finally {
                reader.dispose();
            }
        }
    }

    private static List<Integer> horizontalBorders(java.awt.image.BufferedImage image,
                                                   Map<Integer, Integer> columns, int day) {
        int x = columns.entrySet().stream().filter(e -> e.getValue() == day)
                .findFirst().orElseThrow().getKey();
        int spacing = columns.keySet().stream().filter(other -> other != x)
                .mapToInt(other -> Math.abs(other - x))
                .min().orElse(image.getWidth() / 7);
        int from = Math.max(0, x);
        int to = Math.min(image.getWidth(), x + Math.max(16, spacing / 2));
        List<Integer> borders = new ArrayList<>();
        if (to <= from) {
            return borders;
        }
        boolean previous = false;
        for (int y = 0; y < image.getHeight(); y++) {
            int ink = 0;
            for (int column = from; column < to; column++) {
                int rgb = image.getRGB(column, y);
                if (((rgb >> 16) & 255) + ((rgb >> 8) & 255) + (rgb & 255) < 370) {
                    ink++;
                }
            }
            boolean border = ink * 10 >= (to - from) * 8;
            if (border && !previous) {
                borders.add(y);
            }
            previous = border;
        }
        return borders;
    }

    private static int nearest(Map<Integer, Integer> map, int point) {
        return map.entrySet().stream().min(Comparator.comparingInt(e -> Math.abs(e.getKey() - point)))
                .map(Map.Entry::getValue).orElse(0);
    }

    public static Rule rule(ImportRow row, int total) {
        int day = weekday(row.weekday());
        if (day == 0) {
            day = Integer.parseInt(row.weekday().strip());
        }
        String value = row.weeks().replace("周", "").replace("，", ",").replace("、", ",")
                .replace("至", "-").replace("~", "-").strip();
        boolean odd = value.contains("单");
        boolean even = value.contains("双");
        value = value.replace("单", "").replace("双", "");
        if (value.equals("全部") || (value.isBlank() && (odd || even))) {
            value = "1-" + total;
        }
        Set<Integer> weeks = new TreeSet<>();
        for (String part : value.split(",", -1)) {
            String[] range = part.strip().split("-", -1);
            if (range.length > 2) {
                throw new IllegalArgumentException("周次范围无效");
            }
            int first = Integer.parseInt(range[0]);
            int last = Integer.parseInt(range[range.length - 1]);
            if (first < 1 || last > total || last < first) {
                throw new IllegalArgumentException("周次范围无效");
            }
            for (int i = first; i <= last; i++) {
                if ((!odd || i % 2 == 1) && (!even || i % 2 == 0)) {
                    weeks.add(i);
                }
            }
        }
        return new Rule(0, row.course(), day, Integer.parseInt(row.first()),
                Integer.parseInt(row.last()), List.copyOf(weeks), row.location(), "", null);
    }
}