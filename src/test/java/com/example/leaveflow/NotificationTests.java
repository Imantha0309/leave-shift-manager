package com.example.leaveflow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.example.leaveflow.leave.LeaveRequestRepository;
import com.example.leaveflow.leave.LeaveService;
import com.example.leaveflow.leave.LeaveType;
import com.example.leaveflow.leave.dto.CreateLeaveRequest;
import com.example.leaveflow.notification.MailEvent;
import com.example.leaveflow.notification.MailService;
import com.example.leaveflow.user.Role;
import com.example.leaveflow.user.User;
import com.example.leaveflow.user.UserRepository;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:notify")
@RecordApplicationEvents
class NotificationTests {

    private static final LocalDate BASE = LocalDate.now().plusYears(1).withMonth(3).withDayOfMonth(1);

    @Autowired
    private LeaveService leaveService;

    @Autowired
    private ApplicationEvents events;

    @Autowired
    private UserRepository users;

    @Autowired
    private LeaveRequestRepository requests;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @MockitoBean
    private MailService mailService;

    private User employee;

    @BeforeEach
    void setUp() {
        requests.deleteAll();
        List<User> existing = users.findAll();
        existing.forEach(user -> user.setManager(null));
        users.saveAll(existing);
        users.deleteAll();

        String password = passwordEncoder.encode("secret123");
        User manager = users.save(new User("Max", "max@test.dev", password, Role.MANAGER, null, 20, 10));
        employee = users.save(new User("Alice", "alice@test.dev", password, Role.EMPLOYEE, manager, 20, 10));
    }

    @Test
    void eventIsPublishedWhenLeaveIsCreated() {
        LocalDate monday = nextMonday();

        leaveService.create(employee.getId(), new CreateLeaveRequest(LeaveType.ANNUAL, monday, monday.plusDays(1)));

        assertThat(events.stream(MailEvent.class)).hasSize(1);
    }

    @Test
    void nothingIsSentWhenTheTransactionFails() {
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        LocalDate monday = nextMonday();

        template.execute(status -> {
            leaveService.create(employee.getId(), new CreateLeaveRequest(LeaveType.ANNUAL, monday, monday.plusDays(1)));
            status.setRollbackOnly();
            return null;
        });

        verify(mailService, never()).send(any());
        assertThat(requests.count()).isZero();
    }

    private LocalDate nextMonday() {
        return BASE.with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY));
    }
}
