package employee.managment.leave;

import employee.managment.common.exception.DuplicateFieldException;
import employee.managment.common.exception.ResourceNotFoundException;
import employee.managment.leave.dto.HolidayRequest;
import employee.managment.leave.dto.HolidayResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class HolidayService {

    private final HolidayRepository holidayRepository;

    public HolidayService(HolidayRepository holidayRepository) {
        this.holidayRepository = holidayRepository;
    }

    @PreAuthorize("isAuthenticated()")
    public List<HolidayResponse> getAllHolidays() {
        return holidayRepository.findAllByOrderByHolidayDateAsc()
                .stream()
                .map(LeaveMapper::toHolidayResponse)
                .toList();
    }

    @PreAuthorize("isAuthenticated()")
    public List<HolidayResponse> getHolidaysForYear(int year) {
        LocalDate start = LocalDate.of(year, 1, 1);
        LocalDate end = LocalDate.of(year, 12, 31);
        return holidayRepository.findByHolidayDateBetweenOrderByHolidayDateAsc(start, end)
                .stream()
                .map(LeaveMapper::toHolidayResponse)
                .toList();
    }

    @Transactional
    @PreAuthorize("hasRole('HR')")
    public HolidayResponse createHoliday(HolidayRequest request) {
        if (holidayRepository.existsByHolidayDate(request.holidayDate())) {
            throw new DuplicateFieldException("holidayDate", "A holiday already exists on " + request.holidayDate());
        }

        Holiday saved = holidayRepository.save(Holiday.builder()
                .holidayDate(request.holidayDate())
                .name(request.name().trim())
                .build());
        return LeaveMapper.toHolidayResponse(saved);
    }

    @Transactional
    @PreAuthorize("hasRole('HR')")
    public HolidayResponse updateHoliday(Long id, HolidayRequest request) {
        Holiday holiday = holidayRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Holiday with id " + id + " not found"));

        if (holidayRepository.existsByHolidayDateAndIdNot(request.holidayDate(), id)) {
            throw new DuplicateFieldException("holidayDate", "A holiday already exists on " + request.holidayDate());
        }

        holiday.setHolidayDate(request.holidayDate());
        holiday.setName(request.name().trim());
        return LeaveMapper.toHolidayResponse(holidayRepository.save(holiday));
    }

    @Transactional
    @PreAuthorize("hasRole('HR')")
    public void deleteHoliday(Long id) {
        if (!holidayRepository.existsById(id)) {
            throw new ResourceNotFoundException("Holiday with id " + id + " not found");
        }
        holidayRepository.deleteById(id);
    }
}
