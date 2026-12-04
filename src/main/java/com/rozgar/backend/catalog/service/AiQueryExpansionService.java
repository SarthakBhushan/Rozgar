package com.rozgar.backend.catalog.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rozgar.backend.catalog.dto.response.QueryExpansion;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
@Service
public class AiQueryExpansionService {

    private static final Duration CACHE_TTL = Duration.ofHours(24);
    private static final String CACHE_PREFIX = "search:expand:";
    private static final int MAX_KEYWORDS = 12;

    private static final Set<String> STOP_WORDS = Set.of(
            "a", "an", "the", "and", "or", "for", "of", "to", "in", "on", "at",
            "with", "my", "our", "i", "we", "need", "want", "looking", "buy",
            "find", "get", "business", "shop", "store", "company", "services"
    );

    private static final String SYSTEM_PROMPT = """
            You are a B2B marketplace search query expander for Rozgar (Indian B2B products and services).
            Given a user's search query or business description, return a JSON object with:
            - "keywords": array of 5 to 10 concise search terms (nouns/phrases) for relevant products, raw materials, tools, and services. Always include the core terms from the query itself.
            - "suggestedType": "PRODUCT", "SERVICE", or null if both products and services are relevant.
            Example: query "paint" -> {"keywords":["paint","wall paint","paint brush","roller","primer","putty","painting service"],"suggestedType":null}
            Return ONLY valid JSON.
            """;

    private final RestClient restClient;
    private final RedisTemplate<String, Object> redisTemplate;
    private final ObjectMapper objectMapper;

    @Value("${rozgar.ai.api-key:}")
    private String apiKey;

    @Value("${rozgar.ai.model:gemini-2.5-flash}")
    private String model;

    public AiQueryExpansionService(
            RestClient.Builder builder,
            RedisTemplate<String, Object> redisTemplate,
            @Value("${rozgar.ai.timeout-ms:2500}") long timeoutMs) {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(timeoutMs))
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofMillis(timeoutMs));

        this.restClient = builder
                .baseUrl("https://generativelanguage.googleapis.com/v1beta")
                .requestFactory(requestFactory)
                .build();
        this.redisTemplate = redisTemplate;
        this.objectMapper = new ObjectMapper();
    }

    public QueryExpansion expand(String rawQuery) {
        String normalized = normalize(rawQuery);
        if (normalized.isEmpty()) {
            return new QueryExpansion(List.of(), null, false);
        }

        String cacheKey = CACHE_PREFIX + sha256(normalized);
        QueryExpansion cached = readFromCache(cacheKey);
        if (cached != null) {
            return cached;
        }

        if (apiKey == null || apiKey.isBlank()) {
            return fallback(normalized);
        }

        try {
            QueryExpansion expanded = callGemini(normalized);
            if (!expanded.keywords().isEmpty()) {
                writeToCache(cacheKey, expanded);
                return expanded;
            }
        } catch (Exception e) {
            log.warn("AI query expansion failed for '{}', falling back to keyword search: {}",
                    normalized, e.getMessage());
        }

        return fallback(normalized);
    }

    private QueryExpansion callGemini(String query) throws Exception {
        Map<String, Object> body = Map.of(
                "systemInstruction", Map.of(
                        "parts", List.of(Map.of("text", SYSTEM_PROMPT))
                ),
                "contents", List.of(Map.of(
                        "parts", List.of(Map.of("text", "Query: " + query))
                )),
                "generationConfig", Map.of(
                        "responseMimeType", "application/json",
                        "temperature", 0.2,
                        "maxOutputTokens", 256
                )
        );

        String responseBody = restClient.post()
                .uri("/models/{model}:generateContent?key={key}", model, apiKey)
                .header("Content-Type", "application/json")
                .body(body)
                .retrieve()
                .body(String.class);

        JsonNode root = objectMapper.readTree(responseBody);
        String text = root.path("candidates").path(0)
                .path("content").path("parts").path(0)
                .path("text").asText("");

        if (text.isBlank()) {
            return fallback(query);
        }

        JsonNode parsed = objectMapper.readTree(text);
        Set<String> keywords = new LinkedHashSet<>(tokenize(query));
        JsonNode kwNode = parsed.path("keywords");
        if (kwNode.isArray()) {
            for (JsonNode item : kwNode) {
                String kw = item.asText("").trim().toLowerCase();
                if (!kw.isEmpty() && keywords.size() < MAX_KEYWORDS) {
                    keywords.add(kw);
                }
            }
        }

        String suggestedType = parsed.path("suggestedType").isTextual()
                ? parsed.path("suggestedType").asText().trim().toUpperCase()
                : null;
        if (!"PRODUCT".equals(suggestedType) && !"SERVICE".equals(suggestedType)) {
            suggestedType = null;
        }

        return new QueryExpansion(new ArrayList<>(keywords), suggestedType, true);
    }

    private QueryExpansion fallback(String normalized) {
        return new QueryExpansion(tokenize(normalized), null, false);
    }

    private List<String> tokenize(String query) {
        Set<String> tokens = new LinkedHashSet<>();
        for (String part : query.split("[\\s,;]+")) {
            String clean = part.replaceAll("[^a-z0-9\\-]", "").trim();
            if (clean.length() >= 2 && !STOP_WORDS.contains(clean)) {
                tokens.add(clean);
            }
            if (tokens.size() >= MAX_KEYWORDS) {
                break;
            }
        }
        if (tokens.isEmpty() && !query.isEmpty()) {
            tokens.add(query);
        }
        return new ArrayList<>(tokens);
    }

    private QueryExpansion readFromCache(String key) {
        try {
            Object raw = redisTemplate.opsForValue().get(key);
            if (raw instanceof String json) {
                return objectMapper.readValue(json, QueryExpansion.class);
            }
        } catch (Exception e) {
            log.debug("Redis cache read skipped for {}: {}", key, e.getMessage());
        }
        return null;
    }

    private void writeToCache(String key, QueryExpansion value) {
        try {
            redisTemplate.opsForValue().set(key, objectMapper.writeValueAsString(value), CACHE_TTL);
        } catch (Exception e) {
            log.debug("Redis cache write skipped for {}: {}", key, e.getMessage());
        }
    }

    private String normalize(String q) {
        return q == null ? "" : q.trim().toLowerCase().replaceAll("\\s+", " ");
    }

    private String sha256(String input) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (Exception e) {
            return Integer.toHexString(input.hashCode());
        }
    }
}
