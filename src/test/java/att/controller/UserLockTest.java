package att.controller;

import org.flywaydb.test.annotation.FlywayTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import att.dto.SessionDataDto;
import att.model.DataTime;

import static att.exceptions.ErrorConstants.ATTENDANCE_NOT_FOUND_MSG;
import static att.exceptions.ErrorConstants.LEAVE_DAY_NOT_FOUND_MSG;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UserLockTest extends BaseApiControllerTest {

    private static final int TENANT = 2;
    private static final int FRESH_USER = 77;
    private static final String LOCK_COUNT_SQL =
            "select count(*) from att_user_lock where tenant_id = ? and user_id = ?";

    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private PlatformTransactionManager transactionManager;

    private int lockRows(int tenantId, int userId) {
        return jdbcTemplate.queryForObject(LOCK_COUNT_SQL, Integer.class, tenantId, userId);
    }

    private void createLockRow(int tenantId, int userId) {
        jdbcTemplate.update("insert into att_user_lock (tenant_id, user_id) values (?, ?)", tenantId, userId);
    }

    private SessionDataDto openTodayTask() {
        return generateSessionDataDto(LocalDate.now(), OffsetDateTime.now().truncatedTo(ChronoUnit.MILLIS), null);
    }

    @Test
    @FlywayTest
    @DisplayName("The first write for a user creates the lock row, a second write reuses it")
    void writeCreatesLockRowOnceTest() {
        assertEquals(0, lockRows(TENANT, FRESH_USER), "Reason: a user never written has no lock row");

        ResponseEntity<String> first = sendRequestWithAdmin(HttpMethod.PUT, OPEN_URL, FRESH_USER, TENANT,
                openTodayTask());
        ResponseEntity<String> second = sendRequestWithAdmin(HttpMethod.PUT, OPEN_URL, FRESH_USER, TENANT,
                openTodayTask());

        assertEquals(HttpStatus.OK, first.getStatusCode());
        assertEquals(HttpStatus.OK, second.getStatusCode());
        assertEquals(1, lockRows(TENANT, FRESH_USER), "Reason: both writes share one lock row of the user");
    }

    @Test
    @FlywayTest
    @DisplayName("A read does not create a lock row")
    void readLeavesNoLockRowTest() {
        ResponseEntity<String> response = sendRequestWithAdmin(HttpMethod.GET,
                LEAVE_DAYS_URL + "?startDate=" + LEAVE_RANGE_START + "&endDate=" + LEAVE_RANGE_END, FRESH_USER,
                TENANT, null);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(0, lockRows(TENANT, FRESH_USER), "Reason: reads run without the user lock");
    }

    @Test
    @FlywayTest
    @DisplayName("A request waits a bounded time for a user held by another transaction, then gets 409")
    void lockWaitTimesOutTest() {
        createLockRow(TENANT, USER_ID);

        ResponseEntity<String> blocked = new TransactionTemplate(transactionManager).execute(status -> {
            jdbcTemplate.queryForList(
                    "select user_id from att_user_lock where tenant_id = ? and user_id = ? for update", TENANT,
                    USER_ID);
            return sendRequestWithAdmin(HttpMethod.PUT, OPEN_URL, USER_ID, TENANT, openTodayTask());
        });

        assertEquals(HttpStatus.CONFLICT, blocked.getStatusCode(),
                "Reason: the lock is held, so the request gives up with 409");
        assertTrue(errorMessage(blocked).contains("being changed by another request"),
                "Reason: the caller is told to retry, message: " + errorMessage(blocked));

        ResponseEntity<String> afterRelease = sendRequestWithAdmin(HttpMethod.PUT, OPEN_URL, USER_ID, TENANT,
                openTodayTask());
        assertEquals(HttpStatus.OK, afterRelease.getStatusCode(), "Reason: the user is free once the holder ends");
    }

    @Test
    @FlywayTest
    @DisplayName("Two first-time writes of the same user at once: one succeeds, the other succeeds or gets 409, one lock row")
    void concurrentFirstWritesTest() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        Callable<ResponseEntity<String>> open = () -> {
            start.await();
            return sendRequestWithAdmin(HttpMethod.PUT, OPEN_URL, FRESH_USER, TENANT, openTodayTask());
        };
        Future<ResponseEntity<String>> first = pool.submit(open);
        Future<ResponseEntity<String>> second = pool.submit(open);
        start.countDown();

        List<HttpStatusCode> statuses = List.of(first.get().getStatusCode(), second.get().getStatusCode());
        pool.shutdown();
        long succeeded = statuses.stream().filter(HttpStatus.OK::equals).count();
        assertTrue(succeeded >= 1, "Reason: at least one first-time write succeeds, statuses: " + statuses);
        assertTrue(statuses.stream().allMatch(status -> HttpStatus.OK.equals(status)
                        || HttpStatus.CONFLICT.equals(status)),
                "Reason: a write that loses the lock-row race is told to retry, never a 500, statuses: " + statuses);
        assertEquals(1, lockRows(TENANT, FRESH_USER), "Reason: the race on the lock row ends with one row");
        assertEquals(succeeded, sessionAttendanceTimeRepository
                        .findByTenantIdAndIdUserAndWorkDateOrderByIdDesc(TENANT, FRESH_USER, LocalDate.now()).size(),
                "Reason: every successful open was stored, a rejected one stored nothing");
    }

    @Test
    @FlywayTest
    @DisplayName("An admin edit and the user's close of the same session at once both survive")
    void editAndCloseDoNotLoseEachOtherTest() throws Exception {
        createLockRow(TENANT, USER_ID);
        OffsetDateTime newOpen = OffsetDateTime.now().minusHours(2).truncatedTo(ChronoUnit.MILLIS);
        OffsetDateTime closeAt = OffsetDateTime.now().truncatedTo(ChronoUnit.MILLIS);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        Future<ResponseEntity<String>> edit = pool.submit(() -> {
            start.await();
            return sendRequestWithAdmin(HttpMethod.POST, EDIT_URL, null, TENANT,
                    createEditDataTimeUserDto(SEEDED_TODAY_OPEN_ID, newOpen, null));
        });
        Future<ResponseEntity<String>> close = pool.submit(() -> {
            start.await();
            return sendRequestWithAdmin(HttpMethod.PUT, CLOSE_URL, USER_ID, TENANT,
                    generateSessionDataDto(LocalDate.now(), null, closeAt));
        });
        start.countDown();

        assertEquals(HttpStatus.OK, edit.get().getStatusCode(), "Reason: the edit succeeds");
        assertEquals(HttpStatus.OK, close.get().getStatusCode(), "Reason: the close succeeds");
        pool.shutdown();
        DataTime stored = sessionAttendanceTimeRepository.findById(SEEDED_TODAY_OPEN_ID).orElseThrow();
        assertEquals(newOpen.toInstant(), stored.getOpenSessionDate().toInstant(),
                "Reason: the admin's new open time is kept");
        assertEquals(closeAt.toInstant(), stored.getCloseSessionDate().toInstant(),
                "Reason: the user's close time is kept");
    }

    @Test
    @FlywayTest
    @DisplayName("Editing a session through another user's id is rejected as not found")
    void editRecordOfOtherUserTest() {
        ResponseEntity<String> response = sendRequestWithAdmin(HttpMethod.POST, EDIT_URL, null, TENANT,
                createEditDataTimeUserDto(SEEDED_FINISHED_ID, OTHER_USER_ID, null,
                        OffsetDateTime.parse("2024-01-03T18:00:00Z")));

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertTrue(errorMessage(response).contains(String.format(ATTENDANCE_NOT_FOUND_MSG, SEEDED_FINISHED_ID)),
                "Reason: the row is not visible under a user who does not own it");
    }

    @Test
    @FlywayTest
    @DisplayName("Removing a session through another user's id is rejected and keeps the row")
    void removeRecordOfOtherUserTest() {
        ResponseEntity<String> response = sendDeleteRequestWithAdmin(HttpMethod.DELETE, REMOVE_URL,
                SEEDED_FINISHED_ID, OTHER_USER_ID, TENANT, null);

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertTrue(sessionAttendanceTimeRepository.existsById(SEEDED_FINISHED_ID),
                "Reason: the session of another user must survive");
    }

    @Test
    @FlywayTest
    @DisplayName("Editing a leave day through another user's id is rejected as not found")
    void editLeaveDayOfOtherUserTest() {
        ResponseEntity<String> response = sendRequestWithAdmin(HttpMethod.POST, LEAVE_DAY_CHANGE_URL, null, TENANT,
                createEditLeaveDayDto(SEEDED_LEAVE_SPLIT_ID, OTHER_USER_ID, null, 1.0, 0.0));

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertTrue(errorMessage(response).contains(String.format(LEAVE_DAY_NOT_FOUND_MSG, SEEDED_LEAVE_SPLIT_ID)),
                "Reason: the leave day is not visible under a user who does not own it");
    }

    @Test
    @FlywayTest
    @DisplayName("Removing a leave day through another user's id is rejected and keeps the row")
    void removeLeaveDayOfOtherUserTest() {
        ResponseEntity<String> response = sendDeleteRequestWithAdmin(HttpMethod.DELETE, LEAVE_DAY_REMOVE_URL,
                SEEDED_LEAVE_SICK_ID, OTHER_USER_ID, TENANT, null);

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertTrue(leaveDaysRepository.existsById(SEEDED_LEAVE_SICK_ID),
                "Reason: the leave day of another user must survive");
    }

    @Test
    @FlywayTest
    @DisplayName("An edit without idUser is a bad request, for sessions and for leave days")
    void editWithoutUserIdTest() {
        ResponseEntity<String> session = sendRequestWithAdmin(HttpMethod.POST, EDIT_URL, null, TENANT,
                Map.of("id", SEEDED_FINISHED_ID, "closeSessionDate", "2024-01-03T18:00:00Z"));
        ResponseEntity<String> leaveDay = sendRequestWithAdmin(HttpMethod.POST, LEAVE_DAY_CHANGE_URL, null, TENANT,
                Map.of("id", SEEDED_LEAVE_SPLIT_ID, "vacationAmount", 1.0));

        assertEquals(HttpStatus.BAD_REQUEST, session.getStatusCode(), "Reason: idUser is required on a session edit");
        assertEquals(HttpStatus.BAD_REQUEST, leaveDay.getStatusCode(),
                "Reason: idUser is required on a leave day edit");
    }
}
