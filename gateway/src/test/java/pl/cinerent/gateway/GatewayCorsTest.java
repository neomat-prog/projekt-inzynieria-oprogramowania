package pl.cinerent.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.beans.factory.annotation.Value;

/** DEP-07 and DEP-12: CORS answered by the gateway, also on a request it rejects. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class GatewayCorsTest {

    @Value("${local.server.port}")
    private int port;

    private final HttpClient http = HttpClient.newHttpClient();

    @Test
    void frontendOnGitHubPagesPassesPreflight() throws Exception {
        HttpResponse<Void> response = preflight("https://neomat-prog.github.io");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().allValues("Access-Control-Allow-Origin"))
            .containsExactly("https://neomat-prog.github.io");
    }

    @Test
    void requestWithoutTokenIsRejectedWithCorsHeader() throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/rentals"))
            .POST(HttpRequest.BodyPublishers.ofString("{}"))
            .header("Origin", "https://neomat-prog.github.io")
            .header("Content-Type", "application/json")
            .build();

        HttpResponse<Void> response = http.send(request, HttpResponse.BodyHandlers.discarding());

        assertThat(response.statusCode()).isEqualTo(401);
        assertThat(response.headers().allValues("Access-Control-Allow-Origin"))
            .containsExactly("https://neomat-prog.github.io");
    }

    @Test
    void otherOriginFailsPreflight() throws Exception {
        HttpResponse<Void> response = preflight("https://evil.example");

        assertThat(response.statusCode()).isEqualTo(403);
        assertThat(response.headers().firstValue("Access-Control-Allow-Origin")).isEmpty();
    }

    private HttpResponse<Void> preflight(String origin) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/rentals"))
            .method("OPTIONS", HttpRequest.BodyPublishers.noBody())
            .header("Origin", origin)
            .header("Access-Control-Request-Method", "POST")
            .header("Access-Control-Request-Headers", "Authorization, Content-Type")
            .build();
        return http.send(request, HttpResponse.BodyHandlers.discarding());
    }
}
