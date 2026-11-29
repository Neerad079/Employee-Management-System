package employee.managment.leave;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WorkingDaysCalculatorTest {

    @Mock
    private HolidayRepository holidayRepository;

    private WorkingDaysCalculator calculator;

    @BeforeEach
    void setUp() {
        calculator = new WorkingDaysCalculator(holidayRepository);
    }

    @Test
    void countsWeekdaysExcludingWeekendsAndWeekdayHolidays() {
        // 2027-01-04 (Mon) to 2027-01-12 (Tue) = 9 calendar days:
        // Weekdays: Jan 4,5,6,7,8,11,12 (7 weekdays)
        // Weekend: Jan 9 (Sat), Jan 10 (Sun)
        // Holidays: Jan 6 (Wed) and Jan 9 (Sat - weekend holiday should NOT double subtract!)
        LocalDate start = LocalDate.of(2027, 1, 4);
        LocalDate end = LocalDate.of(2027, 1, 12);

        when(holidayRepository.findByHolidayDateBetweenOrderByHolidayDateAsc(start, end))
                .thenReturn(List.of(
                        Holiday.builder().holidayDate(LocalDate.of(2027, 1, 6)).name("Midweek Holiday").build(),
                        Holiday.builder().holidayDate(LocalDate.of(2027, 1, 9)).name("Saturday Holiday").build()
                ));

        int days = calculator.countWorkingDays(start, end);

        assertThat(days).isEqualTo(6);
    }

    @Test
    void returnsZeroForWeekendOrHolidayOnlyRange() {
        LocalDate sat = LocalDate.of(2027, 1, 9);
        LocalDate sun = LocalDate.of(2027, 1, 10);
        when(holidayRepository.findByHolidayDateBetweenOrderByHolidayDateAsc(sat, sun)).thenReturn(List.of());

        assertThat(calculator.countWorkingDays(sat, sun)).isZero();
    }

    @Test
    void throwsWhenEndDateIsBeforeStartDate() {
        LocalDate start = LocalDate.of(2027, 1, 10);
        LocalDate end = LocalDate.of(2027, 1, 8);

        assertThatThrownBy(() -> calculator.countWorkingDays(start, end))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("End date must be on or after start date");
    }
}
