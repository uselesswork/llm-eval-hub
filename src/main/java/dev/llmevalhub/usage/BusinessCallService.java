package dev.llmevalhub.usage;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class BusinessCallService {
    private final JdbcTemplate jdbc;
    public BusinessCallService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Transactional
    public void create(BusinessCallRequest r) {
        boolean jobType = List.of("resume_analysis", "job_analysis", "match_analysis").contains(r.callType());
        boolean ragType = List.of("query_rewrite", "answer_generation", "evidence_analysis", "web_search", "web_context", "stream_answer").contains(r.callType());
        if (!(r.source().equals("job-agent") && jobType) && !(r.source().equals("qa-system") && ragType)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "来源与调用类型不匹配");
        }
        if ((r.status().equals("success") && r.errorType() != null)
                || (r.status().equals("error") && r.errorType() == null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "状态与错误类型不一致");
        }
        Instant started;
        try { started = Instant.parse(r.startedAt()); }
        catch (RuntimeException e) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "时间无效"); }
        String hash = hash(r);
        String priceId = null;
        BigDecimal cost = null;
        if (r.modelId() != null && r.priceVersion() != null) {
            List<ModelPrice> prices = jdbc.query("""
                SELECT id, model_id, version, currency, input_per_million, output_per_million, created_at
                FROM model_price_versions WHERE model_id = ? AND version = ?
                """, (rs, row) -> new ModelPrice(rs.getString("id"), rs.getString("model_id"),
                    rs.getString("version"), rs.getString("currency"), rs.getBigDecimal("input_per_million"),
                    rs.getBigDecimal("output_per_million"),
                    rs.getObject("created_at", LocalDateTime.class).toInstant(ZoneOffset.UTC)),
                r.modelId(), r.priceVersion());
            if (!prices.isEmpty()) {
                ModelPrice price = prices.get(0);
                priceId = price.id();
                if (r.inputTokens() != null && r.outputTokens() != null)
                    cost = UsageService.calculateCost(r.inputTokens(), r.outputTokens(), price);
            }
        }
        jdbc.update("""
            INSERT INTO business_model_calls
            (source, request_id, call_type, provider, model_id, started_at, latency_ms, status, error_type,
             input_tokens, output_tokens, price_version, price_id, cost, payload_hash, received_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON DUPLICATE KEY UPDATE request_id = request_id
            """, r.source(), r.requestId(), r.callType(), r.provider(), r.modelId(),
            LocalDateTime.ofInstant(started, ZoneOffset.UTC), r.latencyMs(), r.status(), r.errorType(),
            r.inputTokens(), r.outputTokens(), r.priceVersion(), priceId, cost, hash,
            LocalDateTime.ofInstant(Instant.now(), ZoneOffset.UTC));
        String stored = jdbc.queryForObject("SELECT payload_hash FROM business_model_calls WHERE source=? AND request_id=?",
                String.class, r.source(), r.requestId());
        if (!hash.equals(stored)) throw new ResponseStatusException(HttpStatus.CONFLICT, "请求 ID 与已有内容冲突");
    }

    static String hash(BusinessCallRequest r) {
        try {
            Object[] fields = {r.requestId(), r.source(), r.callType(), r.provider(), r.modelId(),
                r.startedAt(), r.latencyMs(), r.status(), r.errorType(), r.inputTokens(),
                r.outputTokens(), r.priceVersion()};
            StringBuilder encoded = new StringBuilder();
            for (Object field : fields) {
                if (field == null) encoded.append("-1:");
                else { String value = field.toString(); encoded.append(value.length()).append(':').append(value); }
            }
            String payload = encoded.toString();
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(payload.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> list() {
        return jdbc.queryForList("""
            SELECT b.source, b.request_id, b.call_type, b.provider, b.model_id, b.started_at,
              b.latency_ms, b.status, b.error_type, b.input_tokens, b.output_tokens,
              b.price_version, b.cost, p.currency, b.received_at
            FROM business_model_calls b LEFT JOIN model_price_versions p ON p.id=b.price_id
            ORDER BY b.started_at DESC LIMIT 100
            """);
    }
}
