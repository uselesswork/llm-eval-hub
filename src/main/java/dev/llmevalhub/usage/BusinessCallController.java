package dev.llmevalhub.usage;

import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/business-calls")
public class BusinessCallController {
    private final BusinessCallService service;

    public BusinessCallController(BusinessCallService service) { this.service = service; }

    @PostMapping
    public Map<String, Object> create(@Valid @RequestBody BusinessCallRequest request) {
        service.create(request);
        return Map.of("requestId", request.requestId(), "accepted", true);
    }

    @GetMapping
    public List<Map<String, Object>> list() { return service.list(); }
}
