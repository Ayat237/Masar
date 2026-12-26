package eg.masar.assistant;

import eg.masar.common.ApiException;
import eg.masar.common.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/** The only class that talks to Gemini. It sends the question and public facts, never anything about the user. */
@Slf4j
@Component
public class GeminiClient {

    /** Must match graphrag/load.py: vectors from different models cannot be compared. */
    private static final String EMBEDDING_MODEL = "gemini-embedding-2";
    private static final int DIMENSIONS = 768;
    private static final String ANSWER_MODEL = "gemini-3.5-flash-lite";
    private static final List<Duration> WAITS = List.of(Duration.ofSeconds(1), Duration.ofSeconds(2), Duration.ofSeconds(4));

    private static final Map<String, Object> ANSWER_SCHEMA = Map.of(
            "type", "OBJECT",
            "properties", Map.of(
                    "known", Map.of("type", "BOOLEAN"),
                    "answer", Map.of("type", "STRING"),
                    "usedLandmarkIds", Map.of("type", "ARRAY", "items", Map.of("type", "STRING"))),
            "required", List.of("known", "answer", "usedLandmarkIds"));

    record Answer(boolean known, String answer, List<String> usedLandmarkIds) {}

    private record Embedded(Values embedding) {
        record Values(List<Double> values) {}
    }

    private record Generated(List<Candidate> candidates) {
        record Candidate(Content content) {}
        record Content(List<Part> parts) {}
        record Part(String text) {}
    }

    private final RestClient http;
    private final JsonMapper json;
    private final String key;

    public GeminiClient(@Value("${app.assistant.gemini-url}") String url,
                        @Value("${app.assistant.gemini-key}") String key, JsonMapper json) {
        // The root .env writes the key in quotes, which Spring keeps as part of the value.
        this.key = key.replaceAll("^[\"']|[\"']$", "").trim();
        this.json = json;
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
        factory.setReadTimeout(Duration.ofSeconds(20));
        this.http = RestClient.builder().baseUrl(url).requestFactory(factory).defaultHeader("x-goog-api-key", this.key).build();
    }

    List<Double> embedQuestion(String question) {
        var body = Map.of(
                "content", Map.of("parts", List.of(Map.of("text", "task: search result | query: " + question))),
                "outputDimensionality", DIMENSIONS);
        return post(EMBEDDING_MODEL + ":embedContent", body, Embedded.class).embedding().values();
    }

    Answer answer(String prompt) {
        var body = Map.of(
                "contents", List.of(Map.of("parts", List.of(Map.of("text", prompt)))),
                "generationConfig", Map.of("temperature", 0, "responseMimeType", "application/json",
                        "responseSchema", ANSWER_SCHEMA));
        var generated = post(ANSWER_MODEL + ":generateContent", body, Generated.class);
        try {
            return json.readValue(generated.candidates().getFirst().content().parts().getFirst().text(), Answer.class);
        } catch (JacksonException | NullPointerException | java.util.NoSuchElementException e) {
            log.warn("Gemini sent an answer that is not in the agreed format");
            throw busy();
        }
    }

    private <T> T post(String method, Object body, Class<T> type) {
        if (key.isEmpty()) throw off();
        for (int attempt = 0; ; attempt++) {
            try {
                return http.post().uri("/" + method).body(body).retrieve().body(type);
            } catch (ResourceAccessException e) {
                log.warn("Gemini could not be reached: {}", e.getMessage());
                throw busy();
            } catch (RestClientResponseException e) {
                int status = e.getStatusCode().value();
                if (status >= 500 && attempt < WAITS.size()) {
                    pause(WAITS.get(attempt));
                    continue;
                }
                var message = e.getResponseBodyAsString();
                log.warn("Gemini answered {}: {}", status, message.substring(0, Math.min(1500, message.length())));
                if (status == 429 && message.contains("PerDay")) throw new ApiException(ErrorCode.AI_DAILY_LIMIT,
                        HttpStatus.TOO_MANY_REQUESTS, "The daily limit of the AI service is used up");
                throw status == 429 || status >= 500 ? busy() : off();
            }
        }
    }

    private static void pause(Duration wait) {
        try {
            Thread.sleep(wait);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw busy();
        }
    }

    private static ApiException busy() {
        return new ApiException(ErrorCode.AI_BUSY, HttpStatus.SERVICE_UNAVAILABLE, "The AI service is busy, try again shortly");
    }

    private static ApiException off() {
        return new ApiException(ErrorCode.AI_OFF, HttpStatus.SERVICE_UNAVAILABLE, "The AI service is not set up or refused the key");
    }
}
