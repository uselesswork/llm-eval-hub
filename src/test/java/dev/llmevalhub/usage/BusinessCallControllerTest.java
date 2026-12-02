package dev.llmevalhub.usage;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

@WebMvcTest(BusinessCallController.class)
class BusinessCallControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean BusinessCallService service;
    private static final String REQUEST = """
        {"requestId":"aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa","source":"job-agent",
         "callType":"resume_analysis","provider":"openai","modelId":null,
         "startedAt":"2026-12-01T00:00:00.000000Z","latencyMs":20,
         "status":"success","errorType":null,"inputTokens":null,"outputTokens":null,"priceVersion":null}
        """;

    @Test void acceptsMissingActualModelAndUsage() throws Exception {
        mvc.perform(post("/api/business-calls").contentType(MediaType.APPLICATION_JSON).content(REQUEST))
            .andExpect(status().isOk()).andExpect(jsonPath("$.accepted").value(true));
    }

    @Test void acceptsRagCallWithMissingModelAndUsage() throws Exception {
        String rag = REQUEST.replace("job-agent", "qa-system").replace("resume_analysis", "evidence_analysis");
        mvc.perform(post("/api/business-calls").contentType(MediaType.APPLICATION_JSON).content(rag))
            .andExpect(status().isOk()).andExpect(jsonPath("$.accepted").value(true));
    }

    @Test void returnsConflictRatherThanAcknowledgingDifferentContent() throws Exception {
        doThrow(new ResponseStatusException(HttpStatus.CONFLICT)).when(service).create(any());
        mvc.perform(post("/api/business-calls").contentType(MediaType.APPLICATION_JSON).content(REQUEST))
            .andExpect(status().isConflict());
    }
}
