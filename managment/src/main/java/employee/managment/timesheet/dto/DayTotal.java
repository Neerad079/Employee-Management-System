package employee.managment.timesheet.dto;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.Locale;

/** Hours logged on one day of the week, used for the day strip and the dashboard bar chart. */
public record DayTotal(LocalDate date, BigDecimal hours, boolean today) {

    /** Bar height relative to a 10h day, capped at 100%. */
    public int percentOfDay() {
        int pct = hours.multiply(BigDecimal.TEN).intValue();
        return Math.min(100, Math.max(0, pct));
    }

    public boolean weekend() {
        return date.getDayOfWeek() == DayOfWeek.SATURDAY || date.getDayOfWeek() == DayOfWeek.SUNDAY;
    }

    public String dayName() {
        return date.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.ENGLISH);
    }

    public String dayInitial() {
        return dayName().substring(0, 1);
    }

    public String hoursText() {
        return HoursFormat.format(hours);
    }

    public boolean empty() {
        return hours.signum() == 0;
    }
}
