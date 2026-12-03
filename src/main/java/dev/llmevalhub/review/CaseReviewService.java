package dev.llmevalhub.review;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class CaseReviewService {
    private final JdbcTemplate jdbc;
    private final Clock clock = Clock.systemUTC();

    public CaseReviewService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public CaseReview create(String runId, String caseId, CreateReviewRequest request) {
        String table = reviewTable(runId, caseId);
        String id = UUID.randomUUID().toString();
        LocalDateTime now = LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
        jdbc.update("""
                INSERT INTO %s (id, run_id, case_id, reviewer, verdict, note, recorded_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """.formatted(table), id, runId, caseId, request.reviewer().trim(), request.verdict().name(),
                request.note(), now);
        return new CaseReview(id, runId, caseId, request.reviewer().trim(),
                request.verdict(), request.note(), now.toInstant(ZoneOffset.UTC));
    }

    @Transactional(readOnly = true)
    public List<CaseReview> list(String runId, String caseId) {
        String table = reviewTable(runId, caseId);
        return jdbc.query("""
                SELECT id, run_id, case_id, reviewer, verdict, note, recorded_at
                FROM %s WHERE run_id = ?
                """.formatted(table) + (caseId == null ? "" : " AND case_id = ?") +
                " ORDER BY recorded_at DESC, id DESC",
                (rs, rowNum) -> new CaseReview(rs.getString("id"), rs.getString("run_id"),
                        rs.getString("case_id"), rs.getString("reviewer"),
                        ReviewVerdict.valueOf(rs.getString("verdict")), rs.getString("note"),
                        rs.getObject("recorded_at", LocalDateTime.class).toInstant(ZoneOffset.UTC)),
                caseId == null ? new Object[] { runId } : new Object[] { runId, caseId });
    }

    @Transactional(readOnly = true)
    public CaseReview get(String id) {
        List<CaseReview> rows = jdbc.query("""
                SELECT id, run_id, case_id, reviewer, verdict, note, recorded_at
                FROM eval_case_reviews WHERE id = ?
                UNION ALL
                SELECT id, run_id, case_id, reviewer, verdict, note, recorded_at
                FROM job_case_reviews WHERE id = ?
                """, (rs, rowNum) -> new CaseReview(rs.getString("id"), rs.getString("run_id"),
                rs.getString("case_id"), rs.getString("reviewer"),
                ReviewVerdict.valueOf(rs.getString("verdict")), rs.getString("note"),
                rs.getObject("recorded_at", LocalDateTime.class).toInstant(ZoneOffset.UTC)), id, id);
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "审核记录不存在");
        }
        if (rows.size() > 1) throw new ResponseStatusException(HttpStatus.CONFLICT, "审核记录标识冲突");
        return rows.get(0);
    }

    private String reviewTable(String runId, String caseId) {
        List<String> sources = jdbc.query("SELECT source_project FROM eval_runs WHERE id = ?",
                (rs, row) -> rs.getString(1), runId);
        if (sources.size() != 1) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "运行不存在");
        String reportTable, caseTable, table;
        switch (sources.get(0)) {
            case "qa-system" -> { reportTable = "qa_report_imports"; caseTable = "eval_case_results"; table = "eval_case_reviews"; }
            case "job-agent" -> { reportTable = "job_report_imports"; caseTable = "job_case_results"; table = "job_case_reviews"; }
            default -> throw new ResponseStatusException(HttpStatus.NOT_FOUND, "运行来源不支持复核");
        }
        Integer found = jdbc.queryForObject("SELECT COUNT(*) FROM " + reportTable + " WHERE run_id = ?",
                Integer.class, runId);
        if (found == null || found == 0) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "导入报告不存在");
        if (caseId != null) {
            found = jdbc.queryForObject("SELECT COUNT(*) FROM " + caseTable + " WHERE run_id = ? AND case_id = ?",
                    Integer.class, runId, caseId);
            if (found == null || found == 0) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "案例不属于该运行");
        }
        return table;
    }
}
