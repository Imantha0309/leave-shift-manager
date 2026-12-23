package com.example.leaveflow.leave;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.Set;

import org.junit.jupiter.api.Test;

class WorkingDaysTest {

    @Test
    void weekendsAreNotCounted() {
        // Friday 2027-03-05 to Monday 2027-03-08
        assertThat(WorkingDays.count(LocalDate.of(2027, 3, 5), LocalDate.of(2027, 3, 8), Set.of())).isEqualTo(2);
    }

    @Test
    void holidaysAreNotCounted() {
        Set<LocalDate> holidays = Set.of(LocalDate.of(2027, 3, 3));
        assertThat(WorkingDays.count(LocalDate.of(2027, 3, 1), LocalDate.of(2027, 3, 5), holidays)).isEqualTo(4);
    }

    @Test
    void fullWeekendHasNoWorkingDays() {
        assertThat(WorkingDays.count(LocalDate.of(2027, 3, 6), LocalDate.of(2027, 3, 7), Set.of())).isZero();
    }
}
