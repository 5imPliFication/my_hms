package vn.hms.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.CookieManager;
import java.net.HttpCookie;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** The browser's flow over real HTTP: XSRF cookie, header echo, 30-day session cookie. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Testcontainers
class DeskLoginHttpTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17");

    @LocalServerPort
    int port;

    final CookieManager cookies = new CookieManager();
    final HttpClient client = HttpClient.newBuilder().cookieHandler(cookies).build();

    private HttpResponse<String> send(String method, String path, String json, boolean withXsrf) throws Exception {
        HttpRequest.Builder req = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .method(method, json == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(json));
        if (json != null) {
            req.header("Content-Type", "application/json");
        }
        if (withXsrf) {
            cookie("XSRF-TOKEN").ifPresent(c -> req.header("X-XSRF-TOKEN", c.getValue()));
        }
        return client.send(req.build(), HttpResponse.BodyHandlers.ofString());
    }

    private Optional<HttpCookie> cookie(String name) {
        return cookies.getCookieStore().getCookies().stream().filter(c -> c.getName().equals(name)).findFirst();
    }

    @Test
    void spaLoginFlowWithRealCookies() throws Exception {
        assertThat(send("GET", "/api/rooms", null, false).statusCode()).isEqualTo(401);

        HttpResponse<String> check = send("GET", "/api/session", null, false);
        assertThat(check.statusCode()).isEqualTo(401);
        assertThat(cookie("XSRF-TOKEN")).isPresent();
        assertThat(cookie("XSRF-TOKEN").get().isHttpOnly()).isFalse();

        // Login without the header is refused by CSRF; with it, it succeeds.
        assertThat(send("POST", "/api/login", "{\"password\":\"test-desk-password\"}", false).statusCode())
                .isEqualTo(403);
        HttpResponse<String> login = send("POST", "/api/login", "{\"password\":\"test-desk-password\"}", true);
        assertThat(login.statusCode()).isEqualTo(204);

        String sessionCookie = login.headers().allValues("Set-Cookie").stream()
                .filter(h -> h.startsWith("JSESSIONID=")).findFirst().orElseThrow();
        assertThat(sessionCookie).contains("HttpOnly").containsIgnoringCase("SameSite=Lax")
                .contains("Max-Age=" + Duration.ofDays(30).toSeconds());
        assertThat(login.body()).doesNotContain("test-desk-password");

        assertThat(send("GET", "/api/rooms", null, false).statusCode()).isEqualTo(200);
        assertThat(send("POST", "/api/rooms/201/clean", null, false).statusCode()).isEqualTo(403);
        assertThat(send("POST", "/api/rooms/201/clean", null, true).statusCode()).isEqualTo(409);

        assertThat(send("POST", "/api/logout", null, true).statusCode()).isEqualTo(204);
        assertThat(send("GET", "/api/rooms", null, false).statusCode()).isEqualTo(401);

        // Straight back in from the login screen, with no request in between.
        assertThat(send("POST", "/api/login", "{\"password\":\"test-desk-password\"}", true).statusCode())
                .isEqualTo(204);
        assertThat(send("GET", "/api/rooms", null, false).statusCode()).isEqualTo(200);
    }
}
