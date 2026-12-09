package io.github.littlegraybigdream.casual;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import rtg.game.GameFamily;
import rtg.game.GameType;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class GameCatalogTest {
    @TestConfiguration(proxyBeanMethods = false)
    static class Registrations {
        @Bean
        GameType catalogFixture() {
            return new GameType("catalog-fixture", 4, () -> {
                throw new AssertionError("Listing game types must not create a room");
            }, 2, false, GameFamily.CUSTOM, 100);
        }
    }

    @Test
    void listsMetadataFromTheRtgRegistration(@Autowired TestRestTemplate http, @Autowired ObjectMapper json)
            throws Exception {
        var response = http.getForEntity("/api/games", String.class);
        assertThat(response.getStatusCode().value()).isEqualTo(200);
        var expected = json.readTree("""
                {"gameId":"catalog-fixture","family":"CUSTOM","minSeats":2,"maxSeats":4}
                """);
        assertThat(json.readTree(response.getBody()).valueStream().toList()).contains(expected,
                json.readTree("""
                        {"gameId":"eight-ball-1v1","family":"CUSTOM","minSeats":2,"maxSeats":2}
                        """),
                json.readTree("""
                        {"gameId":"eight-ball-2v2","family":"CUSTOM","minSeats":4,"maxSeats":4}
                        """));
    }

    @Test
    void rtgWebSocketRespondsToPing(@LocalServerPort int port, @Autowired ObjectMapper json) throws Exception {
        var reply = new CompletableFuture<String>();
        var handler = new TextWebSocketHandler() {
            @Override
            protected void handleTextMessage(WebSocketSession session, TextMessage message) {
                reply.complete(message.getPayload());
            }
        };
        try (var session = new StandardWebSocketClient().execute(handler, "ws://localhost:" + port + "/ws/v1")
                .get(5, TimeUnit.SECONDS)) {
            session.sendMessage(new TextMessage("{\"op\":\"ping\",\"pingTime\":123}"));
            var pong = json.readTree(reply.get(5, TimeUnit.SECONDS));
            assertThat(pong.path("type").asText()).isEqualTo("pong");
            assertThat(pong.path("pingTime").asLong()).isEqualTo(123L);
        }
    }
}
