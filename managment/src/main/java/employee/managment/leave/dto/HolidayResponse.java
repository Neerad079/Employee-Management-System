package employee.managment.leave.dto;

import java.time.LocalDate;

public record HolidayResponse(
        Long id,
        LocalDate holidayDate,
        String name
) {
}
