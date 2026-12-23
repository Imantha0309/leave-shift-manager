package com.example.leaveflow;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.example.leaveflow.leave.HolidayRepository;
import com.example.leaveflow.leave.LeaveRequestRepository;
import com.example.leaveflow.shift.Shift;
import com.example.leaveflow.shift.ShiftRepository;
import com.example.leaveflow.shift.ShiftSwapRepository;
import com.example.leaveflow.user.Role;
import com.example.leaveflow.user.User;
import com.example.leaveflow.user.UserRepository;

import tools.jackson.databind.ObjectMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:swap")
class ShiftSwapTests {

    /** A March 1st in the future, so tests do not depend on today's date. */
    private static final LocalDate BASE = LocalDate.now().plusYears(1).withMonth(3).withDayOfMonth(1);

    @Autowired
    private Environment environment;

    @Autowired
    private UserRepository users;

    @Autowired
    private ShiftRepository shifts;

    @Autowired
    private ShiftSwapRepository swaps;

    @Autowired
    private LeaveRequestRepository leaveRequests;

    @Autowired
    private HolidayRepository holidays;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ObjectMapper objectMapper;

    private final HttpClient client = HttpClient.newHttpClient();
    private String base;
    private User employeeA;
    private User employeeB;
    private Shift shiftA;
    private Shift shiftB;
    private Shift shiftC;
    private Shift shiftD;

    @BeforeEach
    void setUp() {
        base = "http://localhost:" + environment.getProperty("local.server.port");
        swaps.deleteAll();
        shifts.deleteAll();
        leaveRequests.deleteAll();
        holidays.deleteAll();
        List<User> existing = users.findAll();
        existing.forEach(user -> user.setManager(null));
        users.saveAll(existing);
        users.deleteAll();

        String password = passwordEncoder.encode("secret123");
        User hr = users.save(new User("Hana", "hr@test.dev", password, Role.HR, null, 20, 10));
        User manager1 = users.save(new User("Max", "max@test.dev", password, Role.MANAGER, hr, 20, 10));
        User manager2 = users.save(new User("Mia", "mia@test.dev", password, Role.MANAGER, hr, 20, 10));
        employeeA = users.save(new User("Alice", "alice@test.dev", password, Role.EMPLOYEE, manager1, 20, 10));
        employeeB = users.save(new User("Bob", "bob@test.dev", password, Role.EMPLOYEE, manager1, 20, 10));
        User employeeC = users.save(new User("Cara", "cara@test.dev", password, Role.EMPLOYEE, manager2, 20, 10));
        User employeeD = users.save(new User("Dan", "dan@test.dev", password, Role.EMPLOYEE, manager1, 20, 10));

        LocalDate monday = nextMonday();
        shiftA = shifts.save(new Shift(employeeA, monday, LocalTime.of(9, 0), LocalTime.of(17, 0)));
        shiftB = shifts.save(new Shift(employeeB, monday.plusDays(1), LocalTime.of(9, 0), LocalTime.of(17, 0)));
        shiftC = shifts.save(new Shift(employeeC, monday.plusDays(2), LocalTime.of(9, 0), LocalTime.of(17, 0)));
        shiftD = shifts.save(new Shift(employeeD, monday.plusDays(8), LocalTime.of(9, 0), LocalTime.of(17, 0)));
    }

    @Test
    void fullHappyPath() throws Exception {
        String tokenA = login("alice@test.dev");
        String tokenB = login("bob@test.dev");
        String managerToken = login("max@test.dev");

        HttpResponse<String> proposed = propose(tokenA, shiftA.getId(), shiftB.getId());
        assertThat(proposed.statusCode()).isEqualTo(200);
        long swapId = idOf(proposed);
        assertThat(objectMapper.readTree(proposed.body()).get("status").asText()).isEqualTo("AWAITING_COLLEAGUE");

        HttpResponse<String> accepted = post("/api/shifts/swaps/" + swapId + "/accept", null, tokenB);
        assertThat(accepted.statusCode()).isEqualTo(200);
        assertThat(objectMapper.readTree(accepted.body()).get("status").asText()).isEqualTo("PENDING");

        HttpResponse<String> approved = post("/api/shifts/swaps/" + swapId + "/approve", null, managerToken);
        assertThat(approved.statusCode()).isEqualTo(200);
        assertThat(objectMapper.readTree(approved.body()).get("status").asText()).isEqualTo("APPROVED");

        assertThat(shifts.findById(shiftA.getId()).orElseThrow().getOwner().getId()).isEqualTo(employeeB.getId());
        assertThat(shifts.findById(shiftB.getId()).orElseThrow().getOwner().getId()).isEqualTo(employeeA.getId());
    }

    @Test
    void colleagueDeclines() throws Exception {
        String tokenA = login("alice@test.dev");
        String tokenB = login("bob@test.dev");

        long swapId = idOf(propose(tokenA, shiftA.getId(), shiftB.getId()));
        HttpResponse<String> declined = post("/api/shifts/swaps/" + swapId + "/decline", null, tokenB);

        assertThat(declined.statusCode()).isEqualTo(200);
        assertThat(objectMapper.readTree(declined.body()).get("status").asText()).isEqualTo("DECLINED");
    }

    @Test
    void otherTeamIsRejected() throws Exception {
        String tokenA = login("alice@test.dev");

        HttpResponse<String> response = propose(tokenA, shiftA.getId(), shiftC.getId());

        assertThat(response.statusCode()).isEqualTo(422);
    }

    @Test
    void dateClashIsRejected() throws Exception {
        String tokenA = login("alice@test.dev");
        shifts.save(new Shift(employeeA, shiftB.getDate(), LocalTime.of(9, 0), LocalTime.of(13, 0)));

        HttpResponse<String> response = propose(tokenA, shiftA.getId(), shiftB.getId());

        assertThat(response.statusCode()).isEqualTo(422);
    }

    @Test
    void shiftAlreadyInSwapIsRejected() throws Exception {
        String tokenA = login("alice@test.dev");
        String tokenB = login("bob@test.dev");

        assertThat(propose(tokenA, shiftA.getId(), shiftB.getId()).statusCode()).isEqualTo(200);

        HttpResponse<String> second = propose(tokenB, shiftB.getId(), shiftD.getId());

        assertThat(second.statusCode()).isEqualTo(422);
    }

    @Test
    void managerCanAddShiftForReport() throws Exception {
        String managerToken = login("max@test.dev");
        String body = "{\"ownerId\":" + employeeA.getId() + ",\"date\":\"" + nextMonday().plusWeeks(2)
                + "\",\"startTime\":\"08:00\",\"endTime\":\"16:00\"}";

        HttpResponse<String> response = post("/api/shifts", body, managerToken);

        assertThat(response.statusCode()).isEqualTo(201);
    }

    @Test
    void otherTeamManagerCannotAddShift() throws Exception {
        String otherManagerToken = login("mia@test.dev");
        String body = "{\"ownerId\":" + employeeA.getId() + ",\"date\":\"" + nextMonday().plusWeeks(2)
                + "\",\"startTime\":\"08:00\",\"endTime\":\"16:00\"}";

        HttpResponse<String> response = post("/api/shifts", body, otherManagerToken);

        assertThat(response.statusCode()).isEqualTo(403);
    }

    private LocalDate nextMonday() {
        return BASE.with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY));
    }

    private HttpResponse<String> propose(String token, Long requesterShiftId, Long colleagueShiftId) throws Exception {
        String body = "{\"requesterShiftId\":" + requesterShiftId + ",\"colleagueShiftId\":" + colleagueShiftId + "}";
        return post("/api/shifts/swaps", body, token);
    }

    private long idOf(HttpResponse<String> response) {
        return objectMapper.readTree(response.body()).get("id").asLong();
    }

    private String login(String email) throws Exception {
        HttpResponse<String> response = post("/api/auth/login",
                "{\"email\":\"" + email + "\",\"password\":\"secret123\"}", null);
        return objectMapper.readTree(response.body()).get("token").asText();
    }

    private HttpResponse<String> post(String path, String body, String token) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(base + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body == null ? "" : body));
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }
}
