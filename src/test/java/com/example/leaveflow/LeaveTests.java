package com.example.leaveflow;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.example.leaveflow.leave.Holiday;
import com.example.leaveflow.leave.HolidayRepository;
import com.example.leaveflow.leave.LeaveRequestRepository;
import com.example.leaveflow.user.Role;
import com.example.leaveflow.user.User;
import com.example.leaveflow.user.UserRepository;

import tools.jackson.databind.ObjectMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:leave")
class LeaveTests {

    /** A March 1st in the future, so tests do not depend on today's date. */
    private static final LocalDate BASE = LocalDate.now().plusYears(1).withMonth(3).withDayOfMonth(1);

    @Autowired
    private Environment environment;

    @Autowired
    private UserRepository users;

    @Autowired
    private LeaveRequestRepository requests;

    @Autowired
    private HolidayRepository holidays;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ObjectMapper objectMapper;

    private final HttpClient client = HttpClient.newHttpClient();
    private String base;
    private User hr;
    private User manager1;
    private User manager2;
    private User employeeA;

    @BeforeEach
    void setUp() {
        base = "http://localhost:" + environment.getProperty("local.server.port");
        requests.deleteAll();
        holidays.deleteAll();
        List<User> existing = users.findAll();
        existing.forEach(user -> user.setManager(null));
        users.saveAll(existing);
        users.deleteAll();

        String password = passwordEncoder.encode("secret123");
        hr = users.save(new User("Hana", "hr@test.dev", password, Role.HR, null, 20, 10));
        manager1 = users.save(new User("Max", "max@test.dev", password, Role.MANAGER, hr, 20, 10));
        manager2 = users.save(new User("Mia", "mia@test.dev", password, Role.MANAGER, hr, 20, 10));
        employeeA = users.save(new User("Alice", "alice@test.dev", password, Role.EMPLOYEE, manager1, 20, 10));
        users.save(new User("Bob", "bob@test.dev", password, Role.EMPLOYEE, manager2, 20, 10));
    }

    @Test
    void weekendIsNotCounted() throws Exception {
        String token = login("alice@test.dev");
        LocalDate friday = BASE.with(TemporalAdjusters.nextOrSame(DayOfWeek.FRIDAY));
        LocalDate monday = friday.plusDays(3);

        HttpResponse<String> response = get("/api/leave/preview?startDate=" + friday + "&endDate=" + monday, token);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(objectMapper.readTree(response.body()).get("workingDays").asInt()).isEqualTo(2);
    }

    @Test
    void holidayIsNotCounted() throws Exception {
        String token = login("alice@test.dev");
        LocalDate wednesday = BASE.with(TemporalAdjusters.nextOrSame(DayOfWeek.WEDNESDAY));
        holidays.save(new Holiday(wednesday, "Founders Day"));

        HttpResponse<String> response = get(
                "/api/leave/preview?startDate=" + wednesday.minusDays(2) + "&endDate=" + wednesday.plusDays(2), token);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(objectMapper.readTree(response.body()).get("workingDays").asInt()).isEqualTo(4);
    }

    @Test
    void overlapIsRejected() throws Exception {
        String token = login("alice@test.dev");
        LocalDate monday = nextMonday();

        assertThat(createLeave(token, monday, monday.plusDays(1)).statusCode()).isEqualTo(200);
        HttpResponse<String> second = createLeave(token, monday.plusDays(1), monday.plusDays(2));

        assertThat(second.statusCode()).isEqualTo(422);
    }

    @Test
    void balanceLimitIsEnforced() throws Exception {
        employeeA.setAnnualAllowance(2);
        users.save(employeeA);
        String token = login("alice@test.dev");
        LocalDate monday = nextMonday();

        assertThat(createLeave(token, monday, monday.plusDays(1)).statusCode()).isEqualTo(200);
        HttpResponse<String> second = createLeave(token, monday.plusWeeks(1), monday.plusWeeks(1).plusDays(1));

        assertThat(second.statusCode()).isEqualTo(422);
    }

    @Test
    void ownRequestCannotBeApproved() throws Exception {
        String token = login("max@test.dev");
        LocalDate monday = nextMonday();

        long id = idOf(createLeave(token, monday, monday.plusDays(1)));
        HttpResponse<String> response = post("/api/leave/" + id + "/approve", null, token);

        assertThat(response.statusCode()).isEqualTo(403);
    }

    @Test
    void otherTeamsManagerCannotApprove() throws Exception {
        String employeeToken = login("alice@test.dev");
        String otherManagerToken = login("mia@test.dev");
        LocalDate monday = nextMonday();

        long id = idOf(createLeave(employeeToken, monday, monday.plusDays(1)));
        HttpResponse<String> response = post("/api/leave/" + id + "/approve", null, otherManagerToken);

        assertThat(response.statusCode()).isEqualTo(403);
    }

    @Test
    void managerApprovesDirectReport() throws Exception {
        String employeeToken = login("alice@test.dev");
        String managerToken = login("max@test.dev");
        LocalDate monday = nextMonday();

        long id = idOf(createLeave(employeeToken, monday, monday.plusDays(1)));
        HttpResponse<String> response = post("/api/leave/" + id + "/approve", null, managerToken);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(objectMapper.readTree(response.body()).get("status").asText()).isEqualTo("APPROVED");
    }

    private LocalDate nextMonday() {
        return BASE.with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY));
    }

    private HttpResponse<String> createLeave(String token, LocalDate start, LocalDate end) throws Exception {
        String body = "{\"type\":\"ANNUAL\",\"startDate\":\"" + start + "\",\"endDate\":\"" + end + "\"}";
        return post("/api/leave", body, token);
    }

    private long idOf(HttpResponse<String> response) {
        return objectMapper.readTree(response.body()).get("id").asLong();
    }

    private String login(String email) throws Exception {
        HttpResponse<String> response = post("/api/auth/login",
                "{\"email\":\"" + email + "\",\"password\":\"secret123\"}", null);
        return objectMapper.readTree(response.body()).get("token").asText();
    }

    private HttpResponse<String> get(String path, String token) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(base + path))
                .header("Authorization", "Bearer " + token)
                .GET()
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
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
