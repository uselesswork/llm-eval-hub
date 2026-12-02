package dev.llmevalhub.job;

import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/job-comparisons")
public class JobComparisonController {
    private final JobReportService reports;
    public JobComparisonController(JobReportService reports) { this.reports = reports; }

    @GetMapping
    public Comparison compare(@RequestParam String baselineId, @RequestParam String candidateId,
                              @RequestParam String mode) {
        if (!mode.equals("same-source") && !mode.equals("cross-source")) throw invalid("比较模式无效");
        if (baselineId.equals(candidateId)) throw invalid("请选择两个不同的运行");
        JobResults a = reports.findResults(baselineId), b = reports.findResults(candidateId);
        if (a == null || b == null) throw invalid("运行不存在或不是已导入的求职助手报告");
        if (!a.run().sourceProject().equals("job-agent") || !b.run().sourceProject().equals("job-agent"))
            throw invalid("两次运行必须来自求职助手");
        if (!a.run().datasetVersion().equals(b.run().datasetVersion())) throw invalid("案例集不一致");
        if (a.ruleVersion() == null || b.ruleVersion() == null) throw invalid("旧报告缺少规则版本");
        if (!a.ruleVersion().equals(b.ruleVersion())) throw invalid("规则版本不一致");
        boolean same = a.run().resultSource() == b.run().resultSource();
        if (mode.equals("same-source") && !same) throw invalid("结果来源不同，不能进行同来源版本对比");
        if (mode.equals("cross-source") && same) throw invalid("不同来源观察要求两次运行来源不同");
        Map<String, JobReport.Case> before = cases(a), after = cases(b);
        if (!before.keySet().equals(after.keySet())) throw invalid("案例 ID 集合不一致");
        if (before.values().stream().filter(JobReport.Case::passed).count() != a.passedCount()
                || after.values().stream().filter(JobReport.Case::passed).count() != b.passedCount())
            throw invalid("通过数量与案例结果不一致");
        List<CaseChange> changes = new ArrayList<>();
        for (String id : before.keySet()) {
            JobReport.Case x = before.get(id), y = after.get(id);
            if (!x.task().equals(y.task())) throw invalid("案例任务类型不一致");
            Map<String, Boolean> xc = checks(x), yc = checks(y);
            if (!xc.keySet().equals(yc.keySet())) throw invalid("案例检查项集合不一致");
            if (xc.isEmpty() || x.passed() != xc.values().stream().allMatch(Boolean::booleanValue)
                    || y.passed() != yc.values().stream().allMatch(Boolean::booleanValue))
                throw invalid("案例结果与检查项不一致");
            List<CheckChange> diff = new ArrayList<>();
            for (String key : xc.keySet()) if (!xc.get(key).equals(yc.get(key)))
                diff.add(new CheckChange(key, xc.get(key), yc.get(key)));
            if (!x.passed().equals(y.passed()) || !diff.isEmpty())
                changes.add(new CaseChange(id, x.task(), x.passed(), y.passed(), diff));
        }
        if (a.sampleCount() != before.size() || b.sampleCount() != after.size() || a.sampleCount() == 0)
            throw invalid("案例数量不一致");
        return new Comparison(mode, a, b, b.passedCount() - a.passedCount(),
            (double) b.passedCount() / b.sampleCount() - (double) a.passedCount() / a.sampleCount(), changes);
    }
    private static Map<String, JobReport.Case> cases(JobResults r) {
        Map<String, JobReport.Case> result = new TreeMap<>();
        for (JobReport.Case item : r.cases()) if (result.put(item.id(), item) != null) throw invalid("案例 ID 重复");
        return result;
    }
    private static Map<String, Boolean> checks(JobReport.Case c) {
        Map<String, Boolean> result = new TreeMap<>();
        for (JobReport.Check item : c.checks()) if (result.put(item.name(), item.passed()) != null)
            throw invalid("检查项重复");
        return result;
    }
    private static ResponseStatusException invalid(String reason) {
        return new ResponseStatusException(HttpStatus.CONFLICT, reason);
    }
    @ExceptionHandler(ResponseStatusException.class)
    @SuppressWarnings("unused") // 由 Spring 根据注解调用，而非由业务代码直接调用。
    public ResponseEntity<Map<String, String>> handleIncompatible(ResponseStatusException e) {
        return ResponseEntity.status(e.getStatusCode()).body(Map.of(
            "code", "JOB_COMPARISON_INCOMPATIBLE", "reason", Objects.requireNonNullElse(e.getReason(), "比较条件不满足")));
    }
    public record CheckChange(String name, boolean baseline, boolean candidate) { }
    public record CaseChange(String id, String task, boolean baseline, boolean candidate, List<CheckChange> checks) { }
    public record Comparison(String mode, JobResults baseline, JobResults candidate, int passedDelta,
                             double passRateDelta, List<CaseChange> changes) { }
}
