package att.controller;

import org.flywaydb.test.annotation.FlywayTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

import att.dto.LeaveReportRequestDto;
import att.dto.SessionDataDto;
import att.model.DataTime;
import att.model.LeaveDay;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static co.il.attendance.security.SecurityConstants.PLATFORM_TENANT_ID;
import static co.il.attendance.security.SecurityConstants.SecurityRoles.ADMINISTRATOR;
import static co.il.attendance.security.SecurityConstants.SecurityRoles.PLATFORM_ADMIN;
import static org.junit.jupiter.api.Assertions.assertTrue;


public class SecurityControlTest extends BaseApiControllerTest {

    @Test
    @FlywayTest
    @DisplayName("start record for another user (non-admin) - negative")
    void startRecordForbiddenTest() {
        long recordCountBefore = sessionAttendanceTimeRepository.count();
        OffsetDateTime openDate = OffsetDateTime.now();
        SessionDataDto task = generateSessionDataDto(LocalDate.now(), openDate, null);
        ResponseEntity<String> response = sendRequestWithUserRole(HttpMethod.PUT, OPEN_URL,
                OTHER_USER_ID, 123, task, jwtTokenUserTenant_123);
        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertEquals(FORBIDDEN_MESSAGE, errorMessage(response));

        // db state validations
        long countAfter = sessionAttendanceTimeRepository.count();
        assertEquals(recordCountBefore, countAfter,
                String.format("Reason: total count of attendance record should not be changed ,expected:%s ,exist:%s",
                        recordCountBefore, countAfter));
    }

    @Test
    @FlywayTest
    @DisplayName("finish record for another user (non-admin) returns 403")
    void finishRecordForbiddenTest() {
        long recordCountBefore = sessionAttendanceTimeRepository.count();
        OffsetDateTime closeSessionDate = OffsetDateTime.now();
        LocalDate inputWorkDate = closeSessionDate.toLocalDate();
        SessionDataDto task = generateSessionDataDto(inputWorkDate, null, closeSessionDate);
        ResponseEntity<String> response = sendRequestWithUserRole(HttpMethod.PUT, CLOSE_URL,
                2, 123, task, jwtTokenUserTenant_123);
        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertEquals(FORBIDDEN_MESSAGE, errorMessage(response));
        long countAfter = sessionAttendanceTimeRepository.count();
        assertEquals(recordCountBefore, countAfter,
                String.format("Reason: total count of attendance record should not be changed ,expected:%s ,exist:%s",
                        recordCountBefore, countAfter));
    }


    @Test
    @FlywayTest
    @DisplayName("edit record as non-admin returns 403")
    void editRecordForbiddenTest() {
        long recordCountBefore = sessionAttendanceTimeRepository.count();
        OffsetDateTime newFinishTime = OffsetDateTime.parse("2024-01-03T18:00:00Z");
        ResponseEntity<String> response = sendRequestWithUserRole(HttpMethod.POST,
                EDIT_URL, 2, 123,
                createEditDataTimeUserDto(SEEDED_FINISHED_ID, null, newFinishTime), jwtTokenUserTenant_123);
        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertEquals(FORBIDDEN_MESSAGE, errorMessage(response));

        long countAfter = sessionAttendanceTimeRepository.count();
        assertEquals(recordCountBefore, countAfter,
                String.format("Reason: total count of attendance record should not be changed ,expected:%s ,exist:%s",
                        recordCountBefore, countAfter));
        DataTime dataTime = sessionAttendanceTimeRepository.findById(SEEDED_FINISHED_ID).orElseThrow();
        assertNotEquals(dataTime.getCloseSessionDate(), newFinishTime);
    }


    @Test
    @FlywayTest
    @DisplayName("GET /record/records?localDate=... as non-admin returns 403")
    void recordsByDayForbiddenTest() {
        long recordCountBefore = sessionAttendanceTimeRepository.count();
        ResponseEntity<String> response = sendRequestWithUserRole(HttpMethod.GET, range(RANGE_RECORDS_URL, 123456),
                3, 123, null, jwtTokenUserTenant_123);
        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertEquals(FORBIDDEN_MESSAGE, errorMessage(response));

        long countAfter = sessionAttendanceTimeRepository.count();
        assertEquals(recordCountBefore, countAfter,
                String.format("Reason: total count of attendance record should not be changed ,expected:%s ,exist:%s",
                        recordCountBefore, countAfter));
    }

    @Test
    @FlywayTest
    @DisplayName("GET /record/range/records as non-admin returns 403")
    void rangeRecordsForbiddenTest() {
        long recordCountBefore = sessionAttendanceTimeRepository.count();
        ResponseEntity<String> response = sendRequestWithUserRole(HttpMethod.GET,
                range(RANGE_RECORDS_URL, USER_ID), 1, 123, null, jwtTokenUserTenant_123);
        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertEquals(FORBIDDEN_MESSAGE, errorMessage(response));

        long countAfter = sessionAttendanceTimeRepository.count();
        assertEquals(recordCountBefore, countAfter,
                String.format("Reason: total count of attendance record should not be changed ,expected:%s ,exist:%s",
                        recordCountBefore, countAfter));
    }

    @Test
    @FlywayTest
    @DisplayName("GET /record/workdays as non-admin returns 403")
    void workdaysForbiddenTest() {
        long recordCountBefore = sessionAttendanceTimeRepository.count();
        ResponseEntity<String> response = sendRequestWithUserRole(HttpMethod.GET,
                range(WORKDAYS_URL, USER_ID), 2, 123, null, jwtTokenUserTenant_123);
        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertEquals(FORBIDDEN_MESSAGE, errorMessage(response));

        long countAfter = sessionAttendanceTimeRepository.count();
        assertEquals(recordCountBefore, countAfter,
                String.format("Reason: total count of attendance record should not be changed ,expected:%s ,exist:%s",
                        recordCountBefore, countAfter));
    }

    @Test
    @FlywayTest
    @DisplayName("GET /record/minutes as non-admin returns 403")
    void minutesForbiddenTest() {
        long recordCountBefore = sessionAttendanceTimeRepository.count();
        ResponseEntity<String> response = sendRequestWithUserRole(HttpMethod.GET, range(MINUTES_URL
                , USER_ID), null, 123, null, jwtTokenUserTenant_123);
        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertEquals(FORBIDDEN_MESSAGE, errorMessage(response));

        long countAfter = sessionAttendanceTimeRepository.count();
        assertEquals(recordCountBefore, countAfter,
                String.format("Reason: total count of attendance record should not be changed ,expected:%s ,exist:%s",
                        recordCountBefore, countAfter));
    }

    @Test
    @FlywayTest
    @DisplayName("GET /record/overtimeMinutes as non-admin returns 403")
    void overtimeMinutesForbiddenTest() {
        long recordCountBefore = sessionAttendanceTimeRepository.count();
        ResponseEntity<String> response = sendRequestWithUserRole(HttpMethod.GET,
                range(OVERTIME_MINUTES_URL, USER_ID), 1, 123, null, jwtTokenUserTenant_123);
        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertEquals(FORBIDDEN_MESSAGE, errorMessage(response));

        long countAfter = sessionAttendanceTimeRepository.count();
        assertEquals(recordCountBefore, countAfter,
                String.format("Reason: total count of attendance record should not be changed ,expected:%s ,exist:%s",
                        recordCountBefore, countAfter));
    }


    @Test
    @FlywayTest
    @DisplayName("GET /record/check as non-admin returns 403")
    void checkForbiddenTest() {

        long recordCountBefore = sessionAttendanceTimeRepository.count();
        ResponseEntity<String> response = sendRequestWithUserRole(HttpMethod.GET, range(CHECK_URL), USER_ID,
                123, null, jwtTokenUserTenant_123);
        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertEquals(FORBIDDEN_MESSAGE, errorMessage(response));

        long countAfter = sessionAttendanceTimeRepository.count();
        assertEquals(recordCountBefore, countAfter,
                String.format("Reason: total count of attendance record should not be changed ,expected:%s ,exist:%s",
                        recordCountBefore, countAfter));
    }

    @Test
    @FlywayTest
    @DisplayName("DELETE /record/remove/{id} as non-admin returns 403")
    void removeRecordForbiddenTest() {
        long recordCountBefore = sessionAttendanceTimeRepository.count();

        ResponseEntity<String> response = sendRequestWithUserRole(HttpMethod.DELETE,
                String.format(REMOVE_URL, 123, USER_ID, SEEDED_FINISHED_ID), null, 123, null, jwtTokenUserTenant_123);
        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertEquals(FORBIDDEN_MESSAGE, errorMessage(response));
        assertTrue(sessionAttendanceTimeRepository.existsById(SEEDED_FINISHED_ID));

        long countAfter = sessionAttendanceTimeRepository.count();
        assertEquals(recordCountBefore, countAfter,
                String.format("Reason: total count of attendance record should not be changed ,expected:%s ,exist:%s",
                        recordCountBefore, countAfter));
    }

    @Test
    @FlywayTest
    @DisplayName("POST /attendance/addLeaveDays as non-admin returns 403")
    void addLeaveDaysForbiddenTest() {
        long countBefore = leaveDaysRepository.count();
        LeaveReportRequestDto task = generateLeaveReportRequestDto(
                List.of(generateLeaveDayEntryDto(LocalDate.parse("2024-01-15"), 1.0, null)));

        ResponseEntity<String> response = sendRequestWithUserRole(HttpMethod.POST, ADD_LEAVE_DAYS_URL,
                USER_ID, 123, task, jwtTokenUserTenant_123);
        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertEquals(FORBIDDEN_MESSAGE, errorMessage(response));

        long countAfter = leaveDaysRepository.count();
        assertEquals(countBefore, countAfter,
                "Reason: no leave day rows should be persisted for a forbidden request");
    }

    @Test
    @FlywayTest
    @DisplayName("get month statistic (non-admin) - negative")
    void getMonthStatisticForbiddenTest() {
        long countBefore = monthStatisticRepository.count();

        ResponseEntity<String> response = sendRequestWithUserRole(HttpMethod.POST,
                statistic(STATISTIC_URL, "2024-01", USER_ID), null, 123, null, jwtTokenUserTenant_123);
        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertEquals(FORBIDDEN_MESSAGE, errorMessage(response));

        long countAfter = monthStatisticRepository.count();
        assertEquals(countBefore, countAfter,
                "Reason: no statistic row should be persisted for a forbidden request");
    }

    @Test
    @FlywayTest
    @DisplayName("POST /attendance/leaveDayChange as non-admin returns 403")
    void editLeaveDayForbiddenTest() {
        long countBefore = leaveDaysRepository.count();

        ResponseEntity<String> response = sendRequestWithUserRole(HttpMethod.POST, LEAVE_DAY_CHANGE_URL,
                null, 123, createEditLeaveDayDto(SEEDED_LEAVE_SPLIT_ID, null, 1.0, 0.0), jwtTokenUserTenant_123);
        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertEquals(FORBIDDEN_MESSAGE, errorMessage(response));

        LeaveDay untouched = findLeaveDayOrFail(SEEDED_LEAVE_SPLIT_ID);
        assertEquals(0.5, untouched.getVacationAmount(),
                "Reason: correcting leave stays with administrators, so the record must be unchanged");
        assertEquals(0.5, untouched.getSickAmount(),
                "Reason: correcting leave stays with administrators, so the record must be unchanged");
        assertEquals(countBefore, leaveDaysRepository.count(),
                "Reason: no leave day rows should be added or removed by a forbidden request");
    }

    @Test
    @FlywayTest
    @DisplayName("DELETE /attendance/leaveDayRemove/{id} as non-admin returns 403")
    void removeLeaveDayForbiddenTest() {
        long countBefore = leaveDaysRepository.count();

        ResponseEntity<String> response = sendRequestWithUserRole(HttpMethod.DELETE,
                String.format(LEAVE_DAY_REMOVE_URL, 123, USER_ID, SEEDED_LEAVE_SICK_ID), null, 123, null,
                jwtTokenUserTenant_123);
        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertEquals(FORBIDDEN_MESSAGE, errorMessage(response));
        assertTrue(leaveDaysRepository.existsById(SEEDED_LEAVE_SICK_ID),
                "Reason: removing leave stays with administrators, so the record must survive");
        assertEquals(countBefore, leaveDaysRepository.count(),
                "Reason: no leave day rows should be removed by a forbidden request");
    }


    private static final int ATTACKER_TENANT_ID = 999;

    @Test
    @FlywayTest
    @DisplayName("an administrator of another tenant cannot read tenant 2's sessions - 403")
    void adminOfOtherTenantCannotReadTest() {
        ResponseEntity<String> response = sendRequestWithUserRole(HttpMethod.GET, range(RANGE_RECORDS_URL, USER_ID), null, 2,
                null, adminToken(ATTACKER_TENANT_ID));
        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode(),
                "Reason: ADMINISTRATOR manages its own company only, it never bypasses the tenant check");
        assertEquals(FORBIDDEN_MESSAGE, errorMessage(response));
    }

    @Test
    @FlywayTest
    @DisplayName("an administrator of another tenant cannot edit tenant 2's session - 403 and the row is unchanged")
    void adminOfOtherTenantCannotEditTest() {
        DataTime before = sessionAttendanceTimeRepository.findById(SEEDED_FINISHED_ID).orElseThrow();
        OffsetDateTime newFinishTime = OffsetDateTime.parse("2024-01-03T18:00:00Z");
        ResponseEntity<String> response = sendRequestWithUserRole(HttpMethod.POST, EDIT_URL, null, 2,
                createEditDataTimeUserDto(SEEDED_FINISHED_ID, null, newFinishTime), adminToken(ATTACKER_TENANT_ID));
        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertEquals(FORBIDDEN_MESSAGE, errorMessage(response));
        DataTime after = sessionAttendanceTimeRepository.findById(SEEDED_FINISHED_ID).orElseThrow();
        assertEquals(before.getCloseSessionDate(), after.getCloseSessionDate(),
                "Reason: a rejected cross-tenant edit must leave the session untouched");
    }

    @Test
    @FlywayTest
    @DisplayName("the platform admin (PLATFORM_ADMIN in tenant 0) may read any tenant - 200")
    void platformAdminReadsAnyTenantTest() {
        ResponseEntity<String> response = sendRequestWithUserRole(HttpMethod.GET, range(RANGE_RECORDS_URL, USER_ID), null, 2,
                null, platformAdminToken());
        assertEquals(HttpStatus.OK, response.getStatusCode(),
                "Reason: the platform admin is the only caller allowed to name a tenant other than its own");
    }

    @Test
    @FlywayTest
    @DisplayName("PLATFORM_ADMIN outside the platform tenant gets no bypass - 403")
    void platformAdminRoleOutsidePlatformTenantTest() {
        ResponseEntity<String> response = sendRequestWithUserRole(HttpMethod.GET, range(RANGE_RECORDS_URL, USER_ID), null, 2,
                null, mintToken(ADMIN_SUB_ID, ATTACKER_TENANT_ID, PLATFORM_ADMIN.name()));
        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode(),
                "Reason: the bypass needs both the PLATFORM_ADMIN role and the platform tenant");
        assertEquals(FORBIDDEN_MESSAGE, errorMessage(response));
    }

    @Test
    @FlywayTest
    @DisplayName("an administrator in the platform tenant without PLATFORM_ADMIN gets no bypass - 403")
    void platformTenantWithoutPlatformRoleTest() {
        ResponseEntity<String> response = sendRequestWithUserRole(HttpMethod.GET, range(RANGE_RECORDS_URL, USER_ID), null, 2,
                null, mintToken(ADMIN_SUB_ID, PLATFORM_TENANT_ID, ADMINISTRATOR.name()));
        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode(),
                "Reason: the bypass needs both the PLATFORM_ADMIN role and the platform tenant");
        assertEquals(FORBIDDEN_MESSAGE, errorMessage(response));
    }
}
