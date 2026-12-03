package dev.llmevalhub.review;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.web.server.ResponseStatusException;

class CaseReviewServiceTest {
    @Test void jobReviewsAppendOnlyAfterReportAndCaseValidation() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.query(eq("SELECT source_project FROM eval_runs WHERE id = ?"),
                ArgumentMatchers.<RowMapper<String>>any(), eq("job-run"))).thenReturn(List.of("job-agent"));
        when(jdbc.queryForObject(contains("job_report_imports"), eq(Integer.class), eq("job-run"))).thenReturn(1);
        when(jdbc.queryForObject(contains("job_case_results"), eq(Integer.class), eq("job-run"), eq("shared"))).thenReturn(1);
        var service = new CaseReviewService(jdbc);
        var request = new CreateReviewRequest(" tester ", ReviewVerdict.PASS, "synthetic");
        var first = service.create("job-run", "shared", request);
        var second = service.create("job-run", "shared", request);
        assertNotEquals(first.id(), second.id());
        assertEquals("tester", first.reviewer());
        verify(jdbc, times(2)).update(contains("INSERT INTO job_case_reviews"), any(), eq("job-run"),
                eq("shared"), eq("tester"), eq("PASS"), eq("synthetic"), any());
        when(jdbc.queryForObject(contains("job_case_results"), eq(Integer.class), eq("job-run"), eq("other"))).thenReturn(0);
        assertThrows(ResponseStatusException.class, () -> service.create("job-run", "other", request));
    }

    @Test void unknownRunCannotCreateOrListReviews() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.query(eq("SELECT source_project FROM eval_runs WHERE id = ?"),
                ArgumentMatchers.<RowMapper<String>>any(), eq("missing"))).thenReturn(List.of());
        var service = new CaseReviewService(jdbc);
        assertThrows(ResponseStatusException.class, () -> service.list("missing", null));
        assertThrows(ResponseStatusException.class, () -> service.create("missing", "case",
                new CreateReviewRequest("tester", ReviewVerdict.FAIL, null)));
        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }
}
