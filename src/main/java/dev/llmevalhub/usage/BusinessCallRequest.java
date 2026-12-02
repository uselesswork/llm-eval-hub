package dev.llmevalhub.usage;

import jakarta.validation.constraints.*;

public record BusinessCallRequest(
    @NotBlank @Pattern(regexp="[a-f0-9]{32}") String requestId,
    @NotBlank @Pattern(regexp="job-agent|qa-system") String source,
    @NotBlank @Pattern(regexp="resume_analysis|job_analysis|match_analysis|query_rewrite|answer_generation|evidence_analysis|web_search|web_context|stream_answer") String callType,
    @NotBlank @Pattern(regexp="openai|deepseek") String provider,
    @Pattern(regexp="[A-Za-z0-9._:-]{1,128}") String modelId,
    @NotBlank @Pattern(regexp="[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}:[0-9]{2}\\.[0-9]{6}Z") String startedAt,
    @Min(0) @Max(1000000000) Long latencyMs,
    @NotBlank @Pattern(regexp="success|error") String status,
    @Pattern(regexp="timeout|provider_error|invalid_response|unexpected_error") String errorType,
    @Min(0) @Max(1000000000) Long inputTokens,
    @Min(0) @Max(1000000000) Long outputTokens,
    @Pattern(regexp="[A-Za-z0-9._:-]{1,64}") String priceVersion) {}
