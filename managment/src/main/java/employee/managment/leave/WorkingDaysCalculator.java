package employee.managment.leave;

import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Computes billable leave days between startDate and endDate inclusive,
 * excluding Saturdays, Sundays, and organization holidays.
 */
@Component
public class WorkingDaysCalculator {

    private final HolidayRepository holidayRepository;

    public WorkingDaysCalculator(HolidayRepository holidayRepository) {
        this.holidayRepository = holidayRepository;
    }

    public int countWorkingDays(LocalDate startDate, LocalDate endDate) {
        if (startDate == null || endDate == null || endDate.isBefore(startDate)) {
            throw new IllegalArgumentException("End date must be on or after start date");
        }

        Set<LocalDate> holidayDates = holidayRepository
                .findByHolidayDateBetweenOrderByHolidayDateAsc(startDate, endDate)
                .stream()
                .map(Holiday::getHolidayDate)
                .collect(Collectors.toSet());

        int workingDays = 0;
        for (LocalDate date = startDate; !date.isAfter(endDate); date = date.plusDays(1)) {
            DayOfWeek day = date.getDayOfWeek();
            if (day != DayOfWeek.SATURDAY
                    && day != DayOfWeek.SUNDAY
                    && !holidayDates.contains(date)) {
                workingDays++;
            }
        }
        return workingDays;
    }
}
