package vn.hms.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * E02a matrix L-1..L-3, L-5..L-8 (L-4 is RoomControllerTest). Password comes from test config/application.yml.
 * MockMvc's csrf() swaps the CSRF repository, so the real cookie/header flow is in DeskLoginHttpTest.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class AuthControllerTest {

    static final String PASSWORD = "test-desk-password";

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17");

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void reset() {
        jdbc.update("DELETE FROM stay");
        jdbc.update("UPDATE room SET status = 'READY'");
    }

    private ResultActions login(String password) throws Exception {
        return mvc.perform(post("/api/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(password == null ? "{}" : "{\"password\":\"" + password + "\"}")
                .with(csrf()));
    }

    private MockHttpSession loggedIn() throws Exception {
        MvcResult result = login(PASSWORD).andExpect(status().isNoContent()).andReturn();
        MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
        assertThat(session).isNotNull();
        return session;
    }

    private String roomStatus(int room) {
        return jdbc.queryForObject("SELECT status FROM room WHERE number = ?", String.class, room);
    }

    @Test
    void l1_correctPasswordStartsSessionThatOpensTheBoard() throws Exception {
        MvcResult result = login(PASSWORD)
                .andExpect(status().isNoContent())
                .andExpect(content().string(""))
                .andExpect(cookie().exists("XSRF-TOKEN"))
                .andReturn();
        MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);

        mvc.perform(get("/api/rooms").session(session)).andExpect(status().isOk());
        mvc.perform(post("/api/rooms/201/check-in").session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"type\":\"HOURLY\"}"))
                .andExpect(status().isOk());
        assertThat(roomStatus(201)).isEqualTo("OCCUPIED");
    }

    @Test
    void l2_wrongOrEmptyPasswordIsRejectedSlowlyWithoutSession() throws Exception {
        for (String wrong : new String[] {"wrong", "", null}) {
            long start = System.nanoTime();
            MvcResult result = login(wrong)
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.message").value("Sai mật khẩu."))
                    .andReturn();
            long elapsedMs = (System.nanoTime() - start) / 1_000_000;

            assertThat(elapsedMs).as("delay for %s", wrong).isGreaterThanOrEqualTo(900);
            assertThat(result.getRequest().getSession(false)).as("session for %s", wrong).isNull();
        }
    }

    @Test
    void l3_withoutSessionNothingIsReadableOrChangeable() throws Exception {
        mvc.perform(get("/api/rooms"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Vui lòng đăng nhập."))
                .andExpect(jsonPath("$.length()").value(1));

        for (String action : new String[] {"check-in", "check-out", "clean", "cancel-check-in"}) {
            mvc.perform(post("/api/rooms/202/" + action).with(csrf())
                            .contentType(MediaType.APPLICATION_JSON).content("{\"type\":\"HOURLY\"}"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.message").value("Vui lòng đăng nhập."));
        }
        assertThat(roomStatus(202)).isEqualTo("READY");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM stay", Integer.class)).isZero();
    }

    @Test
    void l5_sessionCheckAnswers204WhenLoggedInAnd401WhenNot() throws Exception {
        mvc.perform(get("/api/session")).andExpect(status().isUnauthorized());

        mvc.perform(get("/api/session").session(loggedIn())).andExpect(status().isNoContent());
    }

    @Test
    void l6_logoutEndsTheSession() throws Exception {
        MockHttpSession session = loggedIn();

        mvc.perform(post("/api/logout").session(session).with(csrf())).andExpect(status().isNoContent());

        assertThat(session.isInvalid()).isTrue();
        mvc.perform(get("/api/rooms").session(session)).andExpect(status().isUnauthorized());
    }

    @Test
    void l7_loggedInPostWithoutCsrfTokenIsForbidden() throws Exception {
        MockHttpSession session = loggedIn();

        mvc.perform(post("/api/rooms/203/check-in").session(session)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"type\":\"HOURLY\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/logout").session(session)).andExpect(status().isForbidden());

        assertThat(roomStatus(203)).isEqualTo("READY");
        mvc.perform(get("/api/session").session(session)).andExpect(status().isNoContent());
    }

    /** Not a nested @Configuration, so @SpringBootTest still boots the whole app. */
    @EnableConfigurationProperties(DeskPasswordProperties.class)
    static class PropertiesOnly {
    }

    @Test
    void l8_blankPasswordConfigFailsStartup() {
        ApplicationContextRunner runner = new ApplicationContextRunner().withUserConfiguration(PropertiesOnly.class);

        for (String[] props : new String[][] {{}, {"hms.desk-password="}, {"hms.desk-password=   "}}) {
            runner.withPropertyValues(props).run(ctx -> {
                assertThat(ctx).hasFailed();
                assertThat(ctx.getStartupFailure()).rootCause().hasMessageContaining("HMS_DESK_PASSWORD");
            });
        }
        runner.withPropertyValues("hms.desk-password=secret").run(ctx -> {
            assertThat(ctx).hasNotFailed();
            assertThat(ctx.getBean(DeskPasswordProperties.class).toString()).doesNotContain("secret");
        });
    }
}
