package eg.masar.assistant;

import com.sun.net.httpserver.HttpServer;
import eg.masar.common.ApiException;
import eg.masar.common.ErrorCode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GeminiClientTest {

    private record Canned(int status, String body) {}

    private final Deque<Canned> answers = new ArrayDeque<>();
    private final List<String> keys = new ArrayList<>();
    private HttpServer server;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            keys.add(exchange.getRequestHeaders().getFirst("x-goog-api-key"));
            var next = answers.remove();
            var bytes = next.body().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(next.status(), bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private GeminiClient client(String key) {
        return new GeminiClient("http://127.0.0.1:" + server.getAddress().getPort(), key, JsonMapper.builder().build());
    }

    private ErrorCode failure(String key) {
        return assertThrows(ApiException.class, () -> client(key).embedQuestion("hi")).getCode();
    }

    @Test
    void removesTheQuotesAroundTheKeyAndTriesAgainWhenGeminiIsBusy() {
        answers.add(new Canned(503, "{}"));
        answers.add(new Canned(200, "{\"embedding\":{\"values\":[0.5,0.25]}}"));
        assertEquals(List.of(0.5, 0.25), client("\"my-key\"").embedQuestion("hi"));
        assertEquals(List.of("my-key", "my-key"), keys);
    }

    @Test
    void readsTheAnswer() {
        answers.add(new Canned(200, """
                {"candidates":[{"content":{"parts":[{"text":"{\\"known\\":true,\\"answer\\":\\"نعم\\",\\"usedLandmarkIds\\":[\\"A\\"]}"}]}}],"modelVersion":"x"}"""));
        assertEquals(new GeminiClient.Answer(true, "نعم", List.of("A")), client("k").answer("prompt"));
    }

    @Test
    void anAnswerInAnotherFormatCountsAsBusy() {
        answers.add(new Canned(200, "{\"candidates\":[]}"));
        assertEquals(ErrorCode.AI_BUSY, assertThrows(ApiException.class, () -> client("k").answer("prompt")).getCode());
    }

    @Test
    void tellsTheDailyLimitFromAShortWait() {
        answers.add(new Canned(429, "{\"quotaId\":\"GenerateRequestsPerDayPerProjectPerModel-FreeTier\"}"));
        assertEquals(ErrorCode.AI_DAILY_LIMIT, failure("k"));
        answers.add(new Canned(429, "{\"quotaId\":\"GenerateRequestsPerMinutePerProjectPerModel-FreeTier\"}"));
        assertEquals(ErrorCode.AI_BUSY, failure("k"));
    }

    @Test
    void aMissingOrRefusedKeyTurnsTheAssistantOff() {
        assertEquals(ErrorCode.AI_OFF, failure("\"\""));
        assertEquals(List.of(), keys);
        answers.add(new Canned(400, "{\"reason\":\"API_KEY_INVALID\"}"));
        assertEquals(ErrorCode.AI_OFF, failure("k"));
    }
}
