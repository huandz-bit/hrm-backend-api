package com.hrm.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hrm.entity.EmployeeProfile;
import com.hrm.repository.EmployeeProfileRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class ProfileVectorService {
    private final EmployeeProfileRepository profiles;
    private final NamedParameterJdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final RestTemplate http = embeddingClient();

    private static RestTemplate embeddingClient() {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(15));
        return new RestTemplate(factory);
    }

    @Value("${embedding.enabled:false}") private boolean enabled;
    @Value("${embedding.base-url}") private String baseUrl;
    @Value("${embedding.model}") private String model;
    @Value("${embedding.api-key:}") private String apiKey;
    @Value("${embedding.include-demo:false}") private boolean includeDemo;
    private volatile boolean ready;
    private boolean pgvector;

    public boolean isEnabled() { return enabled; }

    // Reconcile committed profiles, including initial data and changes made directly in PostgreSQL.
    @Scheduled(initialDelay = 1000, fixedDelayString = "${embedding.sync-delay-ms:15000}")
    public void sync() {
        if (!enabled) return;
        try {
            if (!ready) {
                initializeStorage();
            }
            Map<Long, String> stored = new HashMap<>();
            jdbc.query("SELECT user_id, content_key FROM employee_profile_vectors", Map.of(),
                    rs -> { stored.put(rs.getLong(1), rs.getString(2)); });
            for (EmployeeProfile profile : profiles.findAll()) {
                String content = professionalText(profile);
                Long id = profile.getUserId();
                if (content.isBlank()) {
                    if (stored.containsKey(id)) {
                        jdbc.update("DELETE FROM employee_profile_vectors WHERE user_id = :id", Map.of("id", id));
                    }
                    continue;
                }
                String key = contentKey(content);
                if (key.equals(stored.get(id))) continue;
                String vector = embed(content);
                jdbc.update("""
                    INSERT INTO employee_profile_vectors (user_id, content_key, embedding)
                    SELECT user_id, :key, CAST(:vector AS %s) FROM employee_profiles WHERE user_id = :id
                    ON CONFLICT (user_id) DO UPDATE SET content_key = EXCLUDED.content_key,
                        embedding = EXCLUDED.embedding
                    """.formatted(storageType()), Map.of("id", id, "key", key, "vector", storageLiteral(vector)));
            }
        } catch (RuntimeException ex) {
            log.warn("Profile vector sync will retry ({}). Check PostgreSQL and embedding configuration.",
                    ex.getClass().getSimpleName());
        }
    }

    private void initializeStorage() {
        boolean extensionInstalled = Boolean.TRUE.equals(jdbc.getJdbcTemplate().queryForObject(
                "SELECT EXISTS (SELECT 1 FROM pg_extension WHERE extname = 'vector')", Boolean.class));
        pgvector = extensionInstalled;
        jdbc.getJdbcTemplate().execute("""
            CREATE TABLE IF NOT EXISTS employee_profile_vectors (
                user_id bigint PRIMARY KEY REFERENCES employee_profiles(user_id) ON DELETE CASCADE,
                content_key text NOT NULL,
                embedding %s NOT NULL
            )
            """.formatted(storageType()));
        String type = jdbc.getJdbcTemplate().queryForObject("""
            SELECT atttypid::regtype::text FROM pg_attribute
            WHERE attrelid = 'employee_profile_vectors'::regclass AND attname = 'embedding' AND NOT attisdropped
            """, String.class);
        pgvector = "vector".equals(type);
        ready = true;
        log.info("Profile vector storage ready using {}", storageType());
    }

    private String storageType() { return pgvector ? "vector" : "real[]"; }

    private String storageLiteral(String vector) {
        return pgvector ? vector : "{" + vector.substring(1, vector.length() - 1) + "}";
    }

    public Map<Long, Integer> rank(Collection<EmployeeProfile> candidates, String query) {
        if (!ready) throw unavailable();
        Map<Long, String> keys = new HashMap<>();
        for (EmployeeProfile profile : candidates) {
            String content = professionalText(profile);
            if (!content.isBlank()) keys.put(profile.getUserId(), contentKey(content));
        }
        if (keys.isEmpty()) return Map.of();
        try {
            String vector = embed(query);
            Map<Long, Integer> scores = new HashMap<>();
            String searchSql = pgvector ? """
                SELECT user_id, content_key, CASE
                    WHEN vector_dims(embedding) = vector_dims(CAST(:vector AS vector))
                    THEN 1 - (embedding <=> CAST(:vector AS vector))
                END AS similarity
                FROM employee_profile_vectors WHERE user_id IN (:ids)
                """ : """
                WITH query AS (SELECT CAST(:vector AS real[]) AS embedding)
                SELECT p.user_id, p.content_key,
                    CASE WHEN cardinality(p.embedding) = cardinality(q.embedding) THEN (
                        SELECT sum(a * b) / NULLIF(sqrt(sum(a * a) * sum(b * b)), 0)
                        FROM unnest(p.embedding::double precision[], q.embedding::double precision[]) AS pairs(a, b)
                    ) END AS similarity
                FROM employee_profile_vectors p CROSS JOIN query q WHERE p.user_id IN (:ids)
                """;
            jdbc.query(searchSql, Map.of("ids", keys.keySet(), "vector", storageLiteral(vector)), rs -> {
                long id = rs.getLong("user_id");
                double similarity = rs.getDouble("similarity");
                if (!rs.wasNull() && keys.get(id).equals(rs.getString("content_key"))) {
                    scores.put(id, (int) Math.round(Math.max(0, Math.min(1, similarity)) * 100));
                }
            });
            if (scores.isEmpty()) throw unavailable();
            return scores;
        } catch (RuntimeException ex) {
            throw unavailable();
        }
    }

    public String professionalText(EmployeeProfile profile) {
        List<String> sections = new ArrayList<>();
        if (profile.getDepartmentBusiness() != null && !profile.getDepartmentBusiness().isBlank()) {
            add(sections, "Nghiệp vụ phụ trách", List.of(profile.getDepartmentBusiness()));
        }
        add(sections, "Kỹ năng", profile.getSkills(), "name", "skill", "level");
        add(sections, "Học vấn", profile.getEducations(), "degree", "major");
        add(sections, "Chứng chỉ", profile.getCertifications(), "name", "level");
        add(sections, "Ngoại ngữ", profile.getLanguages(), "name", "level");
        JsonNode notes = mapper.valueToTree(profile.getNotes());
        add(sections, "Kinh nghiệm", notes.path("workExperience"), "position", "description");
        return String.join("\n", sections);
    }

    /** Build evidence from professional fields only, without identifiers or free-form CV notes. */
    public String explanationEvidence(EmployeeProfile profile) {
        List<String> sections = new ArrayList<>();
        add(sections, "Kỹ năng", profile.getSkills(), "name", "skill");
        add(sections, "Học vấn", profile.getEducations(), "degree", "major");
        add(sections, "Chứng chỉ", profile.getCertifications(), "name");
        add(sections, "Ngoại ngữ", profile.getLanguages(), "name", "level");
        return String.join("\n", sections);
    }

    private void add(List<String> sections, String label, Object values, String... fields) {
        JsonNode items = mapper.valueToTree(values);
        if (!items.isArray()) return;
        SortedSet<String> entries = new TreeSet<>();
        for (JsonNode item : items) {
            if (item.path("verified").isBoolean() && !item.path("verified").asBoolean()) continue;
            if (!includeDemo && item.path("isDemo").asBoolean()) continue;
            List<String> parts = new ArrayList<>();
            if (item.isTextual()) parts.add(item.asText());
            for (String field : fields) {
                if (item.path(field).isTextual()) parts.add(item.path(field).asText());
            }
            String entry = String.join(" | ", parts.stream().map(String::strip).filter(s -> !s.isBlank()).toList());
            entry = entry.replaceAll("(?iu)[\\w.+-]+@[\\w.-]+\\.[a-z]{2,}|(?<!\\w)\\+?\\d(?:[ .-]?\\d){8,}(?!\\w)", "[ẩn]");
            if (!entry.isBlank()) entries.add(entry.substring(0, Math.min(entry.length(), 350)));
        }
        if (!entries.isEmpty()) sections.add(label + ": " + String.join("; ", entries.stream().limit(12).toList()));
    }

    private String embed(String input) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (!apiKey.isBlank()) headers.setBearerAuth(apiKey);
        JsonNode body = http.postForObject(baseUrl.replaceAll("/+$", "") + "/embeddings",
                new HttpEntity<>(Map.of("model", model, "input", input), headers), JsonNode.class);
        JsonNode vector = body == null ? null : body.path("data").path(0).path("embedding");
        if (vector == null || !vector.isArray() || vector.isEmpty()) throw unavailable();
        boolean nonzero = false;
        StringJoiner result = new StringJoiner(",", "[", "]");
        for (JsonNode component : vector) {
            float value = component.floatValue();
            if (!component.isNumber() || !Float.isFinite(value)) throw unavailable();
            nonzero |= value != 0;
            result.add(Float.toString(value));
        }
        if (!nonzero) throw unavailable();
        return result.toString();
    }

    private String contentKey(String text) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(("v1\n" + baseUrl + "\n" + model + "\n" + text).getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static ResponseStatusException unavailable() {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Chỉ mục hồ sơ hoặc model embedding chưa sẵn sàng. Vui lòng thử lại sau.");
    }
}
