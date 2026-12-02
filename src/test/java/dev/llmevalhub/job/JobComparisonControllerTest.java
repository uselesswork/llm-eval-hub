package dev.llmevalhub.job;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import dev.llmevalhub.run.*;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class JobComparisonControllerTest {
    @Test void handlesMissingErrorReasonSafely() {
        var controller = new JobComparisonController(mock(JobReportService.class));
        var response = controller.handleIncompatible(new ResponseStatusException(HttpStatus.CONFLICT));
        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertEquals("比较条件不满足", java.util.Objects.requireNonNull(response.getBody()).get("reason"));
    }
    private JobResults report(String id, String dataset, String rule, ResultSource source,
                              String caseId, String task, boolean passed, List<JobReport.Check> checks) {
        EvalRunResponse run = new EvalRunResponse(id, "job-agent", id, dataset, null, null,
                source, RunStatus.COMPLETED, Instant.EPOCH, Instant.EPOCH);
        return new JobResults(run, id, "hash", 1, passed ? 1 : 0,
                List.of(new JobReport.Case(caseId, task, passed, checks)), rule);
    }
    private JobReport.Check check(String name, boolean passed) { return new JobReport.Check(name, passed); }

    @Test void matchesChecksByNameAndReportsChanges() {
        JobReportService service = mock(JobReportService.class);
        var a = report("a", "data", "v1", ResultSource.LIVE_MODEL, "x", "job", true,
                List.of(check("one", true), check("two", true)));
        var b = report("b", "data", "v1", ResultSource.LIVE_MODEL, "x", "job", false,
                List.of(check("two", false), check("one", true)));
        when(service.findResults("a")).thenReturn(a); when(service.findResults("b")).thenReturn(b);
        var result = new JobComparisonController(service).compare("a", "b", "same-source");
        assertEquals(-1, result.passedDelta());
        assertEquals("two", result.changes().get(0).checks().get(0).name());
        assertThrows(ResponseStatusException.class, () -> new JobComparisonController(service).compare("a", "b", "cross-source"));
    }

    @Test void requiresKnownMatchingRulesAndExplicitCrossSource() {
        JobReportService service = mock(JobReportService.class);
        var a = report("a", "data", "v1", ResultSource.LIVE_MODEL, "x", "job", true, List.of(check("one", true)));
        when(service.findResults("a")).thenReturn(a);
        var controller = new JobComparisonController(service);
        when(service.findResults("b")).thenReturn(report("b", "data", null, ResultSource.OFFLINE_FIXTURE, "x", "job", true, List.of(check("one", true))));
        assertEquals("旧报告缺少规则版本", assertThrows(ResponseStatusException.class, () -> controller.compare("a", "b", "cross-source")).getReason());
        when(service.findResults("b")).thenReturn(report("b", "data", "v1", ResultSource.OFFLINE_FIXTURE, "x", "job", true, List.of(check("one", true))));
        assertThrows(ResponseStatusException.class, () -> controller.compare("a", "b", "same-source"));
        assertEquals("cross-source", controller.compare("a", "b", "cross-source").mode());
        when(service.findResults("b")).thenReturn(report("b", "other", "v1", ResultSource.OFFLINE_FIXTURE, "x", "job", true, List.of(check("one", true))));
        assertEquals("案例集不一致", assertThrows(ResponseStatusException.class, () -> controller.compare("a", "b", "cross-source")).getReason());
    }

    @Test void rejectsMismatchedRuleCasesTasksAndChecks() {
        JobReportService service = mock(JobReportService.class);
        when(service.findResults("a")).thenReturn(report("a", "data", "v1", ResultSource.LIVE_MODEL,
                "x", "job", true, List.of(check("one", true))));
        var controller = new JobComparisonController(service);
        List<JobResults> bad = List.of(
            report("b", "data", "v2", ResultSource.LIVE_MODEL, "x", "job", true, List.of(check("one", true))),
            report("b", "data", "v1", ResultSource.LIVE_MODEL, "y", "job", true, List.of(check("one", true))),
            report("b", "data", "v1", ResultSource.LIVE_MODEL, "x", "resume", true, List.of(check("one", true))),
            report("b", "data", "v1", ResultSource.LIVE_MODEL, "x", "job", true, List.of(check("other", true)))
        );
        for (var item : bad) {
            when(service.findResults("b")).thenReturn(item);
            assertThrows(ResponseStatusException.class, () -> controller.compare("a", "b", "same-source"));
        }
    }
}
