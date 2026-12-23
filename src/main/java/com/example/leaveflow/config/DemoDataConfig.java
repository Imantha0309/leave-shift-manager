package com.example.leaveflow.config;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;

import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.example.leaveflow.shift.Shift;
import com.example.leaveflow.shift.ShiftRepository;
import com.example.leaveflow.user.Role;
import com.example.leaveflow.user.User;
import com.example.leaveflow.user.UserRepository;

@Configuration
@Profile("demo")
public class DemoDataConfig {

    @Bean
    public ApplicationRunner demoData(UserRepository users, ShiftRepository shifts, PasswordEncoder passwordEncoder) {
        return args -> {
            if (users.count() > 0) {
                return;
            }
            String password = passwordEncoder.encode("demo1234");
            User hr = users.save(new User("Hannah Reed", "hr@leaveflow.test", password, Role.HR, null, 20, 10));
            User manager = users.save(new User("Max Stone", "manager@leaveflow.test", password, Role.MANAGER, hr, 20, 10));
            User alice = users.save(new User("Alice Brown", "alice@leaveflow.test", password, Role.EMPLOYEE, manager, 20, 10));
            User bob = users.save(new User("Bob Diaz", "bob@leaveflow.test", password, Role.EMPLOYEE, manager, 20, 10));
            User carol = users.save(new User("Carol Ng", "carol@leaveflow.test", password, Role.EMPLOYEE, manager, 20, 10));

            LocalDate monday = LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.MONDAY));
            shifts.save(new Shift(alice, monday, LocalTime.of(9, 0), LocalTime.of(17, 0)));
            shifts.save(new Shift(bob, monday.plusDays(1), LocalTime.of(9, 0), LocalTime.of(17, 0)));
            shifts.save(new Shift(carol, monday.plusDays(2), LocalTime.of(9, 0), LocalTime.of(17, 0)));
            shifts.save(new Shift(alice, monday.plusDays(3), LocalTime.of(12, 0), LocalTime.of(20, 0)));
        };
    }
}
