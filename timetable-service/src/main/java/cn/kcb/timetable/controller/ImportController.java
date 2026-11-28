package cn.kcb.timetable.controller;

import cn.kcb.timetable.dto.ConfirmImport;
import cn.kcb.timetable.dto.CreateImport;
import cn.kcb.timetable.dto.EditImport;
import cn.kcb.timetable.dto.ImportPreview;
import cn.kcb.timetable.service.CurrentUserService;
import cn.kcb.timetable.service.ImportService;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/timetable-imports")
public class ImportController {
    private final ImportService imports;
    private final CurrentUserService users;

    public ImportController(ImportService imports, CurrentUserService users) {
        this.imports = imports;
        this.users = users;
    }

    @PostMapping
    public Map<String, String> create(@RequestHeader("Authorization") String authorization,
                                      @RequestBody CreateImport command) {
        return Map.of("id", imports.create(users.id(authorization), authorization, command));
    }

    @GetMapping
    public List<String> history(@RequestHeader("Authorization") String authorization) {
        return imports.history(users.id(authorization));
    }

    @GetMapping("/{id}")
    public ImportPreview read(@RequestHeader("Authorization") String authorization,
                              @PathVariable String id) {
        return imports.preview(users.id(authorization), id);
    }

    @PutMapping("/{id}")
    public void edit(@RequestHeader("Authorization") String authorization,
                     @PathVariable String id,
                     @RequestBody EditImport edit) {
        imports.edit(users.id(authorization), id, edit);
    }

    @PostMapping("/{id}/confirm")
    public ImportPreview confirm(@RequestHeader("Authorization") String authorization,
                                 @PathVariable String id,
                                 @RequestBody ConfirmImport command) {
        return imports.confirm(users.id(authorization), id, command);
    }

    @PostMapping("/{id}/retry")
    public void retry(@RequestHeader("Authorization") String authorization,
                      @PathVariable String id) {
        imports.transition(users.id(authorization), id, false);
    }

    @DeleteMapping("/{id}")
    public void cancel(@RequestHeader("Authorization") String authorization,
                       @PathVariable String id) {
        imports.transition(users.id(authorization), id, true);
    }
}