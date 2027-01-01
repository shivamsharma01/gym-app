package com.example.gym;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.gym.device.domain.AccessDirection;
import com.example.gym.device.domain.AccessResult;
import com.example.gym.device.domain.AttendanceEvent;
import com.example.gym.device.domain.Device;
import com.example.gym.device.domain.DeviceRole;
import com.example.gym.member.Member;
import com.example.gym.support.AbstractIntegrationTest;
import com.example.gym.tenant.Tenant;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class DashboardSummaryIT extends AbstractIntegrationTest {

    private Tenant tenant;
    private String token;
    private Device entry;
    private Device exit;
    private Member grantedTwice;
    private Member grantedOnce;
    private Member deniedMember;

    @BeforeEach
    void setUp() throws Exception {
        resetDatabase();
        tenant = createTenant("Dash Gym", "dash-gym");
        createUser(tenant.getId(), "dash-admin", "dash-admin@gym.local", "GYM_ADMIN");
        token = tokenFor("dash-admin");
        entry = deviceRepository.save(new Device(tenant.getId(), "Entry", DeviceRole.ENTRANCE));
        exit = deviceRepository.save(new Device(tenant.getId(), "Exit", DeviceRole.EXIT));
        grantedTwice = saveMember(tenant.getId(), "MBR-A", "Asha", "Rao", "1");
        grantedOnce = saveMember(tenant.getId(), "MBR-B", "Bala", "Iyer", "2");
        deniedMember = saveMember(tenant.getId(), "MBR-C", "Chitra", "Sen", "3");
    }

    @Test
    void summaryCountsUniquePeopleForTheGymDayOnly() throws Exception {
        ZoneId gymZone = ZoneId.of("Asia/Kolkata");
        LocalDate today = LocalDate.now(gymZone);
        Instant todayMorning = today.atTime(8, 0).atZone(gymZone).toInstant();
        Instant yesterdayEvening = today.minusDays(1).atTime(20, 0).atZone(gymZone).toInstant();

        punch(entry, grantedTwice.getId(), "10", todayMorning, AccessResult.GRANTED, "g1");
        punch(exit, grantedTwice.getId(), "10", todayMorning.plusSeconds(3600), AccessResult.GRANTED, "g2");
        punch(entry, grantedOnce.getId(), "11", todayMorning.plusSeconds(60), AccessResult.GRANTED, "g3");
        punch(entry, deniedMember.getId(), "12", todayMorning.plusSeconds(90), AccessResult.DENIED, "d1");
        punch(entry, deniedMember.getId(), "12", todayMorning.plusSeconds(120), AccessResult.DENIED, "d2");
        punch(entry, null, "99", todayMorning.plusSeconds(150), AccessResult.DENIED, "d3");
        punch(exit, null, "99", todayMorning.plusSeconds(180), AccessResult.DENIED, "d4");
        punch(entry, grantedOnce.getId(), "11", yesterdayEvening, AccessResult.GRANTED, "old-g");
        punch(entry, deniedMember.getId(), "12", yesterdayEvening, AccessResult.DENIED, "old-d");

        mockMvc.perform(get("/api/v1/reports/summary").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.uniqueAttendanceToday").value(2))
                .andExpect(jsonPath("$.uniqueDeniedToday").value(3));
    }

    private void punch(Device device, Long memberId, String deviceUserId, Instant at,
                       AccessResult result, String fingerprint) {
        attendanceEventRepository.save(new AttendanceEvent(
                tenant.getId(), device.getId(), memberId, deviceUserId, at,
                AccessDirection.IN, "FACE", result, null, fingerprint));
    }
}
