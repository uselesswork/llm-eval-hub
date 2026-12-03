package dev.llmevalhub.review;

import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/runs/{runId}")
public class CaseReviewController {
    private final CaseReviewService service;

    public CaseReviewController(CaseReviewService service) {
        this.service = service;
    }

    // 不把校验异常中的用户输入写入默认异常日志或返回给客户端。
    @ExceptionHandler({MethodArgumentNotValidException.class, HttpMessageNotReadableException.class})
    @SuppressWarnings("unused")
    public ResponseEntity<Map<String, String>> invalidReview() {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("message", "复核内容或格式无效"));
    }

    @PostMapping("/cases/{caseId}/reviews")
    public ResponseEntity<CaseReview> create(@PathVariable String runId,
            @PathVariable String caseId, @Valid @RequestBody CreateReviewRequest request) {
        CaseReview review = service.create(runId, caseId, request);
        return ResponseEntity.created(URI.create("/api/reviews/" + review.id())).body(review);
    }

    @GetMapping("/reviews")
    public List<CaseReview> list(@PathVariable String runId) {
        return service.list(runId, null);
    }

    @GetMapping("/cases/{caseId}/reviews")
    public List<CaseReview> listCase(@PathVariable String runId, @PathVariable String caseId) {
        return service.list(runId, caseId);
    }
}
