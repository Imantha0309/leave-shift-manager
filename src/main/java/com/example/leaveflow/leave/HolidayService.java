package com.example.leaveflow.leave;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.leaveflow.common.ConflictException;
import com.example.leaveflow.common.NotFoundException;
import com.example.leaveflow.leave.dto.CreateHolidayRequest;
import com.example.leaveflow.leave.dto.HolidayResponse;

@Service
public class HolidayService {

    private final HolidayRepository holidays;

    public HolidayService(HolidayRepository holidays) {
        this.holidays = holidays;
    }

    @Transactional(readOnly = true)
    public List<HolidayResponse> findAll() {
        return holidays.findAll().stream().map(HolidayResponse::from).toList();
    }

    @Transactional
    public HolidayResponse create(CreateHolidayRequest request) {
        if (holidays.existsByDate(request.date())) {
            throw new ConflictException("A holiday already exists on " + request.date());
        }
        return HolidayResponse.from(holidays.save(new Holiday(request.date(), request.name())));
    }

    @Transactional
    public void delete(Long id) {
        if (!holidays.existsById(id)) {
            throw new NotFoundException("Holiday " + id + " not found");
        }
        holidays.deleteById(id);
    }
}
