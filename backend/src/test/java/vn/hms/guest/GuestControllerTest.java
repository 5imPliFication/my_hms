package vn.hms.guest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** E02b matrix G-1..G-12, run as the logged-in desk with a CSRF token. */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class GuestControllerTest {

    static final String FULL = """
            {"idType":"CCCD","idNumber":" 001090000123 ","fullName":" Nguyễn Văn An ","dateOfBirth":"1990-05-17",
             "placeOfBirth":"Hà Nội","gender":"MALE","nationality":"Việt Nam","homeAddress":"  "}""";

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17");

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void reset() {
        jdbc.update("DELETE FROM guest");
        jdbc.update("DELETE FROM stay");
        jdbc.update("UPDATE room SET status = 'READY'");
    }

    private long checkIn(int room, String type) throws Exception {
        String body = mvc.perform(post("/api/rooms/{n}/check-in", room)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"type\":\"" + type + "\"}")
                        .with(user("desk")).with(csrf()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.stay.id")).longValue();
    }

    private ResultActions roomAction(int room, String action) throws Exception {
        return mvc.perform(post("/api/rooms/{n}/" + action, room).with(user("desk")).with(csrf()));
    }

    private ResultActions add(long stay, String json) throws Exception {
        return mvc.perform(post("/api/stays/{s}/guests", stay)
                .contentType(MediaType.APPLICATION_JSON).content(json).with(user("desk")).with(csrf()));
    }

    private long addId(long stay, String json) throws Exception {
        String body = add(stay, json).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private ResultActions edit(long stay, long guest, String json) throws Exception {
        return mvc.perform(put("/api/stays/{s}/guests/{g}", stay, guest)
                .contentType(MediaType.APPLICATION_JSON).content(json).with(user("desk")).with(csrf()));
    }

    private ResultActions remove(long stay, long guest) throws Exception {
        return mvc.perform(delete("/api/stays/{s}/guests/{g}", stay, guest).with(user("desk")).with(csrf()));
    }

    private ResultActions list(long stay) throws Exception {
        return mvc.perform(get("/api/stays/{s}/guests", stay).with(user("desk")));
    }

    private ResultActions board() throws Exception {
        return mvc.perform(get("/api/rooms").with(user("desk")));
    }

    private int guestCount() {
        return jdbc.queryForObject("SELECT count(*) FROM guest", Integer.class);
    }

    @Test
    void g1_addGuestSavesItOnTheStayTrimmed() throws Exception {
        long stay = checkIn(301, "OVERNIGHT");

        add(stay, FULL)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.idType").value("CCCD"))
                .andExpect(jsonPath("$.idNumber").value("001090000123"))
                .andExpect(jsonPath("$.fullName").value("Nguyễn Văn An"))
                .andExpect(jsonPath("$.dateOfBirth").value("1990-05-17"))
                .andExpect(jsonPath("$.placeOfBirth").value("Hà Nội"))
                .andExpect(jsonPath("$.gender").value("MALE"))
                .andExpect(jsonPath("$.nationality").value("Việt Nam"))
                .andExpect(jsonPath("$.homeAddress").doesNotExist())
                .andExpect(jsonPath("$.idComplete").value(true));

        list(stay).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].fullName").value("Nguyễn Văn An"));
    }

    @Test
    void g1_partialGuestIsKeptAndMarkedIncomplete() throws Exception {
        long stay = checkIn(301, "OVERNIGHT");

        add(stay, "{\"fullName\":\"Trần Thị Bình\",\"idNumber\":\"   \"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.idNumber").doesNotExist())
                .andExpect(jsonPath("$.idComplete").value(false));
        assertThat(guestCount()).isEqualTo(1);
    }

    @Test
    void g2_blankFullNameIsRejected() throws Exception {
        long stay = checkIn(301, "OVERNIGHT");

        add(stay, "{\"fullName\":\"   \",\"idNumber\":\"123\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Vui lòng nhập họ tên khách."));
        add(stay, "{\"idNumber\":\"123\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Vui lòng nhập họ tên khách."));
        add(stay, "{\"fullName\":\"An\",\"dateOfBirth\":\"1990-02-31\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").isString());
        add(stay, "{\"fullName\":\"An\",\"dateOfBirth\":\"" + java.time.LocalDate.now().plusDays(2) + "\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Ngày sinh không được ở tương lai."));
        assertThat(guestCount()).isZero();
    }

    @Test
    void g3_severalGuestsAreListedInOrderAdded() throws Exception {
        long stay = checkIn(302, "OVERNIGHT");
        addId(stay, FULL);
        addId(stay, "{\"fullName\":\"Trần Thị Bình\"}");

        list(stay).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].fullName").value("Nguyễn Văn An"))
                .andExpect(jsonPath("$[1].fullName").value("Trần Thị Bình"));
    }

    @Test
    void g4_editGuestReturnsSavedValues() throws Exception {
        long stay = checkIn(302, "HOURLY");
        long guest = addId(stay, "{\"fullName\":\"Bình\"}");

        edit(stay, guest, """
                {"idType":"PASSPORT","idNumber":"C1234567","fullName":"Trần Thị Bình","dateOfBirth":"1985-12-01",
                 "placeOfBirth":"Huế","gender":"FEMALE","nationality":"Việt Nam","homeAddress":"12 Lê Lợi"}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(guest))
                .andExpect(jsonPath("$.idType").value("PASSPORT"))
                .andExpect(jsonPath("$.fullName").value("Trần Thị Bình"))
                .andExpect(jsonPath("$.gender").value("FEMALE"))
                .andExpect(jsonPath("$.homeAddress").value("12 Lê Lợi"))
                .andExpect(jsonPath("$.idComplete").value(true));

        list(stay).andExpect(jsonPath("$[0].dateOfBirth").value("1985-12-01"));
    }

    @Test
    void g5_removeGuestTakesItOffTheStay() throws Exception {
        long stay = checkIn(303, "OVERNIGHT");
        long first = addId(stay, FULL);
        addId(stay, "{\"fullName\":\"Bình\"}");

        remove(stay, first).andExpect(status().isNoContent());

        list(stay).andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].fullName").value("Bình"));
    }

    @Test
    void g6_closedOrUnknownStayIsRejected() throws Exception {
        long stay = checkIn(401, "OVERNIGHT");
        long guest = addId(stay, FULL);
        roomAction(401, "check-out").andExpect(status().isOk());

        add(stay, FULL).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(GuestService.STAY_CLOSED));
        edit(stay, guest, "{\"fullName\":\"Khác\"}").andExpect(status().isConflict());
        remove(stay, guest).andExpect(status().isConflict());
        list(stay).andExpect(jsonPath("$[0].fullName").value("Nguyễn Văn An"));
        assertThat(guestCount()).isEqualTo(1);

        long missing = stay + 1000;
        add(missing, FULL).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(GuestService.STAY_NOT_FOUND));
        edit(missing, guest, FULL).andExpect(status().isNotFound());
        remove(missing, guest).andExpect(status().isNotFound());
        list(missing).andExpect(status().isNotFound());
        mvc.perform(get("/api/stays/abc/guests").with(user("desk"))).andExpect(status().isNotFound());
        assertThat(guestCount()).isEqualTo(1);
    }

    @Test
    void g7_guestOfAnotherStayIsRejected() throws Exception {
        long stayA = checkIn(402, "OVERNIGHT");
        long stayB = checkIn(403, "OVERNIGHT");
        long guestOfA = addId(stayA, FULL);

        edit(stayB, guestOfA, "{\"fullName\":\"Khác\"}").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(GuestService.GUEST_NOT_FOUND));
        remove(stayB, guestOfA).andExpect(status().isNotFound());
        remove(stayA, guestOfA + 1000).andExpect(status().isNotFound());

        list(stayA).andExpect(jsonPath("$[0].fullName").value("Nguyễn Văn An"));
    }

    @Test
    void g8_overnightStayWithoutCompleteGuestsIsMarked() throws Exception {
        long stay = checkIn(201, "OVERNIGHT");
        checkIn(202, "HOURLY");

        // board index: 201 → 0, 202 → 1
        board().andExpect(jsonPath("$[0].stay.guestCount").value(0))
                .andExpect(jsonPath("$[0].stay.guestInfoMissing").value(true))
                .andExpect(jsonPath("$[1].stay.guestInfoMissing").value(false));

        addId(stay, FULL);
        addId(stay, "{\"fullName\":\"Bình\",\"idType\":\"CCCD\"}");

        board().andExpect(jsonPath("$[0].stay.guestCount").value(2))
                .andExpect(jsonPath("$[0].stay.guestInfoMissing").value(true));
    }

    @Test
    void g9_overnightStayWithCompleteGuestsIsNotMarked() throws Exception {
        long stay = checkIn(203, "OVERNIGHT");
        addId(stay, FULL);
        long second = addId(stay, "{\"fullName\":\"Bình\"}");
        edit(stay, second, FULL.replace("Nguyễn Văn An", "Trần Thị Bình")).andExpect(status().isOk());

        board().andExpect(jsonPath("$[2].number").value(203))
                .andExpect(jsonPath("$[2].stay.guestCount").value(2))
                .andExpect(jsonPath("$[2].stay.guestInfoMissing").value(false));
    }

    @Test
    void g10_cancelCheckInDeletesStayAndItsGuests() throws Exception {
        long stay = checkIn(301, "OVERNIGHT");
        addId(stay, FULL);
        addId(stay, "{\"fullName\":\"Bình\"}");

        roomAction(301, "cancel-check-in").andExpect(status().isOk()).andExpect(jsonPath("$.status").value("READY"));

        assertThat(guestCount()).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM stay", Integer.class)).isZero();
    }

    @Test
    void g11_checkOutKeepsGuestsWithTheClosedStay() throws Exception {
        long stay = checkIn(302, "OVERNIGHT");
        addId(stay, FULL);

        roomAction(302, "check-out").andExpect(status().isOk());

        assertThat(jdbc.queryForObject("SELECT count(*) FROM guest WHERE stay_id = ?", Integer.class, stay))
                .isEqualTo(1);
        list(stay).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void g12_guestEndpointsNeedTheDeskLogin() throws Exception {
        long stay = checkIn(303, "OVERNIGHT");
        long guest = addId(stay, FULL);

        mvc.perform(get("/api/stays/{s}/guests", stay)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/stays/{s}/guests", stay).contentType(MediaType.APPLICATION_JSON).content(FULL)
                .with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(put("/api/stays/{s}/guests/{g}", stay, guest).contentType(MediaType.APPLICATION_JSON)
                .content(FULL).with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/stays/{s}/guests/{g}", stay, guest).with(csrf()))
                .andExpect(status().isUnauthorized());
        assertThat(guestCount()).isEqualTo(1);
    }
}
