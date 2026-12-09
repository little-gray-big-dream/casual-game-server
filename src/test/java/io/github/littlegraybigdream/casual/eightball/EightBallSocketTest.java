package io.github.littlegraybigdream.casual.eightball;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class EightBallSocketTest {
    @LocalServerPort int port;

    @Test void twoPlayersShootOnceAndRecoverTheSameTurnAfterReconnect() throws Exception {
        try (var host = new Client(port); var guest = new Client(port)) {
            host.send("""
                    {"op":"create","game":"eight-ball-1v1"}
                    """);
            String room = host.event("joined").get("room").asText();
            guest.send("{\"op\":\"join\",\"room\":\"" + room + "\"}");
            JsonNode seat = guest.event("joined");
            host.send("{\"op\":\"ready\"}");
            guest.send("{\"op\":\"ready\"}");
            var start = host.until(e -> e.path("phase").asText().equals("PLAYING"));
            assertThat(start.at("/game/balls").size()).isEqualTo(16);
            assertThat(start.at("/game/activeSeat").asInt()).isZero();

            String shot = """
                    {"op":"input","seq":1,"action":{"type":"shoot","turnId":1,"angleDeg":0,"power":0.01}}
                    """;
            guest.send(shot);
            assertThat(guest.event("error").get("code").asText()).isEqualTo("NOT_YOUR_TURN");
            host.send(shot);
            host.send(shot);
            var stopped = host.until(e -> e.at("/game/stage").asText().equals("BALL_IN_HAND"));
            assertThat(stopped.at("/game/lastResult/foul").asText()).isEqualTo("NO_CONTACT");
            assertThat(stopped.get("lastSeq").asInt()).isEqualTo(1);
            assertThat(stopped.at("/game/turnId").asLong()).isEqualTo(2);
            guest.close();
            host.until(e -> e.path("paused").asBoolean());
            try (var resumed = new Client(port)) {
                resumed.send("{\"op\":\"resume\",\"room\":\"" + room + "\",\"token\":" + seat.get("token") + "}");
                assertThat(resumed.event("joined").get("you").asInt()).isEqualTo(1);
                var restored = resumed.event("state");
                assertThat(restored.at("/game/turnId").asInt()).isEqualTo(2);
                assertThat(restored.get("lastSeq").asInt()).isZero();
                resumed.send("""
                        {"op":"input","seq":1,"action":{"type":"placeCue","turnId":2,"x":750,"y":250}}
                        """);
                assertThat(resumed.event("error").get("code").asText()).isEqualTo("INVALID_PLACEMENT");
                resumed.send("""
                        {"op":"input","seq":1,"action":{"type":"placeCue","turnId":2,"x":300,"y":200}}
                        """);
                var placed = host.until(e -> e.at("/game/turnId").asInt() == 2
                        && e.at("/game/stage").asText().equals("AIMING"));
                assertThat(placed.at("/game/balls/0/x").asDouble()).isEqualTo(300);
                resumed.send("{\"op\":\"leave\"}");
                assertThat(host.until(e -> e.path("phase").asText().equals("FINISHED")).get("end").asText())
                        .isEqualTo("LEFT");
            }
        }
    }

    private static class Client extends TextWebSocketHandler implements AutoCloseable {
        private static final ObjectMapper JSON = new ObjectMapper();
        private final LinkedBlockingQueue<JsonNode> events = new LinkedBlockingQueue<>();
        private final WebSocketSession session;

        Client(int port) throws Exception {
            session = new StandardWebSocketClient().execute(this, "ws://localhost:" + port + "/ws/v1")
                    .get(5, TimeUnit.SECONDS);
        }

        @Override protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
            events.add(JSON.readTree(message.getPayload()));
        }

        void send(String text) throws Exception { session.sendMessage(new TextMessage(text)); }
        JsonNode event(String type) throws Exception { return until(e -> e.path("type").asText().equals(type)); }

        JsonNode until(Predicate<JsonNode> predicate) throws Exception {
            long deadline = System.nanoTime() + Duration.ofSeconds(6).toNanos();
            while (System.nanoTime() < deadline) {
                var message = events.poll(deadline - System.nanoTime(), TimeUnit.NANOSECONDS);
                if (message == null) break;
                if (predicate.test(message)) return message;
            }
            throw new AssertionError("Timed out waiting for the expected WebSocket event");
        }

        @Override public void close() throws Exception {
            if (session.isOpen()) session.close();
        }
    }
}
