package cn.kcb.common.feign;

import cn.kcb.common.api.ProjectionPiece;
import cn.kcb.common.api.ProjectionSource;
import cn.kcb.common.api.Term;
import cn.kcb.common.api.TermSnapshot;
import cn.kcb.common.api.Week;
import cn.kcb.common.config.InternalFeignConfiguration;
import java.time.LocalDate;
import java.util.List;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "kcb-timetable", contextId = "timetableClient", path = "/internal/timetable",
        configuration = InternalFeignConfiguration.class)
public interface TimetableClient {
    @GetMapping("/terms")
    List<Term> terms(@RequestParam("owner") long owner);

    @GetMapping("/week")
    Week week(@RequestParam("owner") long owner,
              @RequestParam("termId") long termId,
              @RequestParam(value = "date", required = false) LocalDate date);

    @GetMapping("/projection/snapshot")
    ResponseEntity<TermSnapshot> projectionSnapshot(@RequestParam("termId") long termId);

    @GetMapping("/projection/pieces")
    List<ProjectionPiece> projectionPieces(@RequestParam("termId") long termId,
                                           @RequestParam("version") long version);

    @GetMapping("/projection/sources")
    List<ProjectionSource> projectionSources();
}