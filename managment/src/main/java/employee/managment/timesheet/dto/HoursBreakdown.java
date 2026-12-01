package employee.managment.timesheet.dto;

import employee.managment.timesheet.BillingType;
import employee.managment.timesheet.TimesheetEntry;
import employee.managment.timesheet.WorkLocation;

import java.math.BigDecimal;
import java.util.Collection;

/**
 * Hour totals split the two ways payroll cares about: monetized vs non-monetized,
 * and on-site vs work-from-home.
 */
public record HoursBreakdown(
        BigDecimal total,
        BigDecimal monetized,
        BigDecimal nonMonetized,
        BigDecimal onSite,
        BigDecimal wfh
) {

    public static final HoursBreakdown ZERO =
            new HoursBreakdown(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);

    public static HoursBreakdown of(Collection<TimesheetEntry> entries) {
        HoursBreakdown result = ZERO;
        for (TimesheetEntry entry : entries) {
            result = result.plus(entry);
        }
        return result;
    }

    public HoursBreakdown plus(TimesheetEntry entry) {
        BigDecimal h = entry.getHours();
        boolean money = entry.getBillingType() == BillingType.MONETIZED;
        boolean site = entry.getWorkLocation() == WorkLocation.ON_SITE;
        return new HoursBreakdown(
                total.add(h),
                money ? monetized.add(h) : monetized,
                money ? nonMonetized : nonMonetized.add(h),
                site ? onSite.add(h) : onSite,
                site ? wfh : wfh.add(h)
        );
    }

    public HoursBreakdown plus(HoursBreakdown other) {
        return new HoursBreakdown(
                total.add(other.total),
                monetized.add(other.monetized),
                nonMonetized.add(other.nonMonetized),
                onSite.add(other.onSite),
                wfh.add(other.wfh)
        );
    }

    public boolean isEmpty() {
        return total.signum() == 0;
    }

    /** Share of monetized hours, 0–100, for progress bars. */
    public int monetizedPercent() {
        if (total.signum() == 0) {
            return 0;
        }
        return monetized.multiply(BigDecimal.valueOf(100)).divide(total, 0, java.math.RoundingMode.HALF_UP).intValue();
    }

    /** Progress toward a weekly target (e.g. 40h), 0–100. */
    public int percentOfTarget(int targetHours) {
        if (targetHours <= 0) {
            return 0;
        }
        int pct = total.multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(targetHours), 0, java.math.RoundingMode.HALF_UP).intValue();
        return Math.min(100, pct);
    }

    public String totalText() {
        return HoursFormat.format(total);
    }

    public String monetizedText() {
        return HoursFormat.format(monetized);
    }

    public String nonMonetizedText() {
        return HoursFormat.format(nonMonetized);
    }

    public String onSiteText() {
        return HoursFormat.format(onSite);
    }

    public String wfhText() {
        return HoursFormat.format(wfh);
    }
}
