package employee.managment.timesheet;

import employee.managment.common.exception.InvalidStateException;
import employee.managment.common.exception.ResourceNotFoundException;
import employee.managment.timesheet.dto.TimesheetReviewRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

@Controller
@RequestMapping("/ui/hr/timesheets")
public class HrTimesheetPageController {

    private final TimesheetService timesheetService;

    public HrTimesheetPageController(TimesheetService timesheetService) {
        this.timesheetService = timesheetService;
    }

    @GetMapping
    public String weekOverview(
            @RequestParam(value = "week", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate week,
            Model model) {
        model.addAttribute("overview", timesheetService.getWeekOverview(week));
        model.addAttribute("currentWeekStart", TimesheetService.weekStartOf(timesheetService.today()));
        return "hr/timesheets";
    }

    @GetMapping("/{id}")
    public String timesheetDetail(@PathVariable Long id, Model model) {
        model.addAttribute("sheet", timesheetService.getTimesheet(id));
        return "hr/timesheet-detail";
    }

    @PostMapping("/{id}/approve")
    public String approve(
            @PathVariable Long id,
            @RequestParam(value = "comment", required = false) String comment,
            RedirectAttributes redirectAttributes) {
        try {
            var sheet = timesheetService.approve(id, new TimesheetReviewRequest(comment));
            redirectAttributes.addFlashAttribute("successMessage",
                    "Approved " + sheet.totals().totalText() + " hours for " + sheet.employeeName() + ".");
            return "redirect:/ui/hr/timesheets?week=" + sheet.weekStart();
        } catch (InvalidStateException | ResourceNotFoundException | AccessDeniedException | IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/ui/hr/timesheets/" + id;
        }
    }

    @PostMapping("/{id}/reject")
    public String reject(
            @PathVariable Long id,
            @RequestParam(value = "comment", required = false) String comment,
            RedirectAttributes redirectAttributes) {
        try {
            var sheet = timesheetService.reject(id, new TimesheetReviewRequest(comment));
            redirectAttributes.addFlashAttribute("successMessage",
                    "Timesheet returned to " + sheet.employeeName() + " for changes.");
            return "redirect:/ui/hr/timesheets?week=" + sheet.weekStart();
        } catch (InvalidStateException | ResourceNotFoundException | AccessDeniedException | IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/ui/hr/timesheets/" + id;
        }
    }

    /** Payroll export for one week, downloaded as CSV. */
    @GetMapping("/export")
    public ResponseEntity<byte[]> exportCsv(
            @RequestParam(value = "week", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate week) {
        LocalDate weekStart = TimesheetService.weekStartOf(week != null ? week : timesheetService.today());
        byte[] body = timesheetService.exportWeekCsv(weekStart).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"timesheets-" + weekStart + ".csv\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(body);
    }
}
