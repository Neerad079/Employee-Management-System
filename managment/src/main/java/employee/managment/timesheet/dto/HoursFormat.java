package employee.managment.timesheet.dto;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Formats hour quantities for display: 8 → "8", 7.50 → "7.5", 0.25 → "0.25". */
public final class HoursFormat {

    private HoursFormat() {
    }

    public static String format(BigDecimal hours) {
        if (hours == null) {
            return "0";
        }
        BigDecimal scaled = hours.setScale(2, RoundingMode.HALF_UP).stripTrailingZeros();
        return scaled.scale() < 0 ? scaled.setScale(0).toPlainString() : scaled.toPlainString();
    }
}
