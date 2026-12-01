package employee.managment.timesheet;

import employee.managment.timesheet.dto.HoursBreakdown;
import employee.managment.timesheet.dto.HoursFormat;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TimesheetUnitTest {

    @Test
    void weekStartIsAlwaysTheMonday() {
        assertThat(TimesheetService.weekStartOf(LocalDate.of(2026, 12, 1))).isEqualTo(LocalDate.of(2026, 11, 30)); // Tue
        assertThat(TimesheetService.weekStartOf(LocalDate.of(2026, 11, 30))).isEqualTo(LocalDate.of(2026, 11, 30)); // Mon
        assertThat(TimesheetService.weekStartOf(LocalDate.of(2026, 12, 6))).isEqualTo(LocalDate.of(2026, 11, 30));  // Sun
    }

    @Test
    void statusWorkflowRules() {
        assertThat(TimesheetStatus.DRAFT.isEditable()).isTrue();
        assertThat(TimesheetStatus.REJECTED.isEditable()).isTrue();
        assertThat(TimesheetStatus.SUBMITTED.isEditable()).isFalse();
        assertThat(TimesheetStatus.APPROVED.isEditable()).isFalse();
        assertThat(TimesheetStatus.SUBMITTED.canReview()).isTrue();
        assertThat(TimesheetStatus.APPROVED.canReview()).isFalse();
        assertThat(TimesheetStatus.DRAFT.canReview()).isFalse();
    }

    @Test
    void hoursBreakdownSplitsByBillingAndLocation() {
        HoursBreakdown totals = HoursBreakdown.of(List.of(
                entry("8", WorkLocation.ON_SITE, BillingType.MONETIZED),
                entry("2.5", WorkLocation.WFH, BillingType.NON_MONETIZED),
                entry("1.5", WorkLocation.WFH, BillingType.MONETIZED)));

        assertThat(totals.total()).isEqualByComparingTo("12");
        assertThat(totals.monetized()).isEqualByComparingTo("9.5");
        assertThat(totals.nonMonetized()).isEqualByComparingTo("2.5");
        assertThat(totals.onSite()).isEqualByComparingTo("8");
        assertThat(totals.wfh()).isEqualByComparingTo("4");
        assertThat(totals.monetizedPercent()).isEqualTo(79);
        assertThat(totals.percentOfTarget(40)).isEqualTo(30);
        assertThat(HoursBreakdown.ZERO.monetizedPercent()).isZero();
    }

    @Test
    void hoursAreFormattedWithoutNoise() {
        assertThat(HoursFormat.format(new BigDecimal("8.00"))).isEqualTo("8");
        assertThat(HoursFormat.format(new BigDecimal("7.50"))).isEqualTo("7.5");
        assertThat(HoursFormat.format(new BigDecimal("0.25"))).isEqualTo("0.25");
        assertThat(HoursFormat.format(new BigDecimal("40"))).isEqualTo("40");
        assertThat(HoursFormat.format(null)).isEqualTo("0");
    }

    @Test
    void csvCellsAreQuotedAndFormulaSafe() {
        assertThat(TimesheetService.csvCell("Acme \"Web\"")).isEqualTo("\"Acme \"\"Web\"\"\"");
        assertThat(TimesheetService.csvCell("=SUM(A1)")).isEqualTo("\"'=SUM(A1)\"");
        assertThat(TimesheetService.csvCell(null)).isEqualTo("\"\"");
    }

    private static TimesheetEntry entry(String hours, WorkLocation location, BillingType billing) {
        return TimesheetEntry.builder()
                .hours(new BigDecimal(hours))
                .workLocation(location)
                .billingType(billing)
                .workDate(LocalDate.of(2026, 11, 30))
                .build();
    }
}
