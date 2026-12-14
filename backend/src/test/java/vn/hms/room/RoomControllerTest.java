package vn.hms.room;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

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

/** E01 behaviour, run as the logged-in desk with a CSRF token (E02a L-4). */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class RoomControllerTest {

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

    private ResultActions checkIn(int room, String type) throws Exception {
        return mvc.perform(post("/api/rooms/{n}/check-in", room)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"type\":\"" + type + "\"}")
                .with(user("desk")).with(csrf()));
    }

    private ResultActions action(int room, String action) throws Exception {
        return mvc.perform(post("/api/rooms/{n}/" + action, room).with(user("desk")).with(csrf()));
    }

    private String roomStatus(int room) {
        return jdbc.queryForObject("SELECT status FROM room WHERE number = ?", String.class, room);
    }

    private int stayCount(int room) {
        return jdbc.queryForObject("SELECT count(*) FROM stay WHERE room_number = ?", Integer.class, room);
    }

    @Test
    void boardListsNineRoomsByFloorWithOpenStay() throws Exception {
        checkIn(302, "HOURLY").andExpect(status().isOk());

        mvc.perform(get("/api/rooms").with(user("desk")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(9)))
                .andExpect(jsonPath("$[0].number").value(201))
                .andExpect(jsonPath("$[0].floor").value(2))
                .andExpect(jsonPath("$[0].status").value("READY"))
                .andExpect(jsonPath("$[0].stay").value(nullValue()))
                .andExpect(jsonPath("$[8].number").value(403))
                .andExpect(jsonPath("$[8].floor").value(4))
                .andExpect(jsonPath("$[4].number").value(302))
                .andExpect(jsonPath("$[4].status").value("OCCUPIED"))
                .andExpect(jsonPath("$[4].stay.type").value("HOURLY"))
                .andExpect(jsonPath("$[4].stay.checkedInAt").value(org.hamcrest.Matchers.endsWith("+07:00")));
    }

    @Test
    void checkInOpensStayAndOccupiesRoom() throws Exception {
        checkIn(201, "OVERNIGHT")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OCCUPIED"))
                .andExpect(jsonPath("$.stay.type").value("OVERNIGHT"))
                .andExpect(jsonPath("$.stay.checkedInAt").value(notNullValue()));

        assertThat(roomStatus(201)).isEqualTo("OCCUPIED");
        assertThat(stayCount(201)).isEqualTo(1);
    }

    @Test
    void checkInOnOccupiedRoomIsRejected() throws Exception {
        checkIn(201, "HOURLY").andExpect(status().isOk());

        checkIn(201, "OVERNIGHT")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Phòng 201 đang có khách."));

        assertThat(roomStatus(201)).isEqualTo("OCCUPIED");
        assertThat(stayCount(201)).isEqualTo(1);
    }

    @Test
    void checkInOnNeedsCleaningRoomIsRejected() throws Exception {
        jdbc.update("UPDATE room SET status = 'NEEDS_CLEANING' WHERE number = 203");

        checkIn(203, "HOURLY")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Phòng 203 chưa dọn xong."));

        assertThat(roomStatus(203)).isEqualTo("NEEDS_CLEANING");
        assertThat(stayCount(203)).isZero();
    }

    @Test
    void checkInWithoutTypeIsBadRequest() throws Exception {
        mvc.perform(post("/api/rooms/201/check-in").contentType(MediaType.APPLICATION_JSON).content("{}")
                        .with(user("desk")).with(csrf()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Vui lòng chọn loại thuê: theo giờ hoặc qua đêm."));
        assertThat(roomStatus(201)).isEqualTo("READY");
    }

    @Test
    void checkOutClosesStayAndKeepsRecord() throws Exception {
        checkIn(301, "HOURLY").andExpect(status().isOk());

        action(301, "check-out")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("NEEDS_CLEANING"))
                .andExpect(jsonPath("$.stay").value(nullValue()));

        assertThat(roomStatus(301)).isEqualTo("NEEDS_CLEANING");
        Integer closed = jdbc.queryForObject(
                "SELECT count(*) FROM stay WHERE room_number = 301 AND checked_in_at IS NOT NULL"
                        + " AND checked_out_at IS NOT NULL AND checked_out_at >= checked_in_at",
                Integer.class);
        assertThat(closed).isEqualTo(1);
    }

    @Test
    void checkOutWithoutOpenStayIsRejected() throws Exception {
        action(201, "check-out")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Phòng 201 không có khách."));

        jdbc.update("UPDATE room SET status = 'NEEDS_CLEANING' WHERE number = 202");
        action(202, "check-out").andExpect(status().isConflict());

        assertThat(roomStatus(201)).isEqualTo("READY");
        assertThat(roomStatus(202)).isEqualTo("NEEDS_CLEANING");
    }

    @Test
    void cancelCheckInDeletesOpenStayAndReadiesRoom() throws Exception {
        checkIn(401, "HOURLY").andExpect(status().isOk());

        action(401, "cancel-check-in")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("READY"));

        assertThat(roomStatus(401)).isEqualTo("READY");
        assertThat(stayCount(401)).isZero();
    }

    @Test
    void cancelCheckInWithoutOpenStayIsRejected() throws Exception {
        action(401, "cancel-check-in")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Phòng 401 không có khách."));

        assertThat(roomStatus(401)).isEqualTo("READY");
    }

    @Test
    void cancelCheckInKeepsEarlierClosedStays() throws Exception {
        checkIn(402, "HOURLY").andExpect(status().isOk());
        action(402, "check-out").andExpect(status().isOk());
        action(402, "clean").andExpect(status().isOk());
        checkIn(402, "OVERNIGHT").andExpect(status().isOk());

        action(402, "cancel-check-in").andExpect(status().isOk());

        assertThat(stayCount(402)).isEqualTo(1);
    }

    @Test
    void markCleanedReadiesRoom() throws Exception {
        checkIn(202, "HOURLY").andExpect(status().isOk());
        action(202, "check-out").andExpect(status().isOk());

        action(202, "clean")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("READY"));

        assertThat(roomStatus(202)).isEqualTo("READY");
    }

    @Test
    void markCleanedOnRoomNotNeedingCleaningIsRejected() throws Exception {
        action(202, "clean")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Phòng 202 không cần dọn."));

        checkIn(203, "HOURLY");
        action(203, "clean").andExpect(status().isConflict());
        assertThat(roomStatus(203)).isEqualTo("OCCUPIED");
    }

    @Test
    void doubleTapCreatesOnlyOneStay() throws Exception {
        checkIn(303, "HOURLY").andExpect(status().isOk());
        checkIn(303, "HOURLY").andExpect(status().isConflict());

        action(303, "check-out").andExpect(status().isOk());
        action(303, "check-out").andExpect(status().isConflict());

        assertThat(stayCount(303)).isEqualTo(1);
    }

    @Test
    void concurrentCheckInsCreateOnlyOneStay() throws Exception {
        int attempts = 8;
        ExecutorService pool = Executors.newFixedThreadPool(attempts);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> results = new ArrayList<>();
        try {
            for (int i = 0; i < attempts; i++) {
                Callable<Integer> task = () -> {
                    start.await();
                    return checkIn(403, "HOURLY").andReturn().getResponse().getStatus();
                };
                results.add(pool.submit(task));
            }
            start.countDown();
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> f : results) {
                statuses.add(f.get());
            }
            assertThat(statuses).filteredOn(s -> s == 200).hasSize(1);
            assertThat(statuses).filteredOn(s -> s == 409).hasSize(attempts - 1);
        } finally {
            pool.shutdownNow();
        }
        assertThat(stayCount(403)).isEqualTo(1);
        assertThat(roomStatus(403)).isEqualTo("OCCUPIED");
    }

    @Test
    void unknownRoomIsNotFound() throws Exception {
        checkIn(999, "HOURLY")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Không tìm thấy phòng 999."));
        action(999, "check-out").andExpect(status().isNotFound());
        action(999, "clean").andExpect(status().isNotFound());
        action(999, "cancel-check-in").andExpect(status().isNotFound());
        action(0, "clean").andExpect(status().isNotFound());
        mvc.perform(post("/api/rooms/abc/clean").with(user("desk")).with(csrf())).andExpect(status().isNotFound());
    }
}
