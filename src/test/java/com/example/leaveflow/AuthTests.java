package com.example.leaveflow;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.example.leaveflow.user.Role;
import com.example.leaveflow.user.User;
import com.example.leaveflow.user.UserRepository;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:auth")
class AuthTests {

    @Autowired
    private Environment environment;

    @Autowired
    private UserRepository users;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ObjectMapper objectMapper;

    private final HttpClient client = HttpClient.newHttpClient();
    private String base;

    @BeforeEach
    void setUp() {
        base = "http://localhost:" + environment.getProperty("local.server.port");
        users.deleteAll();
        users.save(new User("Alice", "alice@test.dev", passwordEncoder.encode("secret123"), Role.EMPLOYEE, null, 20, 10));
        users.save(new User("Hana", "hr@test.dev", passwordEncoder.encode("secret123"), Role.HR, null, 20, 10));
    }

    @Test
    void loginWithGoodCredentialsReturnsToken() throws Exception {
        HttpResponse<String> response = post("/api/auth/login",
                "{\"email\":\"alice@test.dev\",\"password\":\"secret123\"}", null);

        assertThat(response.statusCode()).isEqualTo(200);
        JsonNode body = objectMapper.readTree(response.body());
        assertThat(body.get("token").asText()).isNotBlank();
        assertThat(body.get("user").get("role").asText()).isEqualTo("EMPLOYEE");
    }

    @Test
    void loginWithWrongPasswordIsRejected() throws Exception {
        HttpResponse<String> response = post("/api/auth/login",
                "{\"email\":\"alice@test.dev\",\"password\":\"wrong-password\"}", null);

        assertThat(response.statusCode()).isEqualTo(401);
    }

    @Test
    void requestWithoutTokenIsRejected() throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(base + "/api/me")).GET().build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode()).isEqualTo(401);
        assertThat(response.headers().firstValue("Content-Type").orElse(""))
                .startsWith("application/problem+json");
    }

    @Test
    void employeeCannotManageUsers() throws Exception {
        String token = login("alice@test.dev");

        HttpResponse<String> response = post("/api/users",
                "{\"name\":\"New\",\"email\":\"new@test.dev\",\"password\":\"secret123\",\"role\":\"EMPLOYEE\"}",
                token);

        assertThat(response.statusCode()).isEqualTo(403);
    }

    @Test
    void malformedJsonIsRejected() throws Exception {
        HttpResponse<String> response = post("/api/auth/login", "{\"email\": \"broken", null);

        assertThat(response.statusCode()).isEqualTo(400);
    }

    @Test
    void invalidEmailIsRejected() throws Exception {
        HttpResponse<String> response = post("/api/auth/login",
                "{\"email\":\"not-an-email\",\"password\":\"secret123\"}", null);

        assertThat(response.statusCode()).isEqualTo(400);
    }

    @Test
    void unknownPathReturns404() throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(base + "/no-such-page")).GET().build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode()).isEqualTo(404);
    }

    private String login(String email) throws Exception {
        HttpResponse<String> response = post("/api/auth/login",
                "{\"email\":\"" + email + "\",\"password\":\"secret123\"}", null);
        return objectMapper.readTree(response.body()).get("token").asText();
    }

    private HttpResponse<String> post(String path, String body, String token) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(base + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body));
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }
}
