package dev.llmevalhub.usage;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

class BusinessCallServiceTest {
    private BusinessCallRequest event(String model) {
        return new BusinessCallRequest("a".repeat(32), "job-agent", "resume_analysis", "openai",
            model, "2026-12-01T00:00:00.000000Z", 20L, "success", null, null, null, null);
    }

    @Test void identicalDuplicateIsAcceptedButDifferentContentConflicts() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        BusinessCallService service = new BusinessCallService(jdbc);
        BusinessCallRequest original = event(null);
        when(jdbc.queryForObject(anyString(), eq(String.class), any(), any()))
            .thenReturn(BusinessCallService.hash(original));
        assertDoesNotThrow(() -> service.create(original));
        assertDoesNotThrow(() -> service.create(original));
        assertThrows(ResponseStatusException.class, () -> service.create(event("other-model")));
        assertNotEquals(BusinessCallService.hash(original), BusinessCallService.hash(event("null")));
    }
}
