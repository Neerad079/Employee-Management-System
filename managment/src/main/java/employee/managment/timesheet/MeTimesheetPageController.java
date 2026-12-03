package employee.managment.timesheet;

import employee.managment.common.exception.InvalidStateException;
import employee.managment.common.exception.ResourceNotFoundException;
import employee.managment.timesheet.dto.TimesheetEntryForm;
import employee.managment.timesheet.dto.TimesheetWeekResponse;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;

@Controller
@RequestMapping("/ui/me/timesheet")
public class MeTimesheetPageController {

    private final TimesheetService timesheetService;
    private final ProjectService projectService;

    public MeTimesheetPageController(TimesheetService timesheetService, ProjectService projectService) {
        this.timesheetService = timesheetService;
        this.projectService = projectService;
    }

    @GetMapping
    public String myTimesheet(
            @RequestParam(value = "week", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate week,
            Model model) {
        TimesheetWeekResponse sheet = timesheetService.getMyWeek(week);
        if (!model.containsAttribute("entryForm")) {
            TimesheetEntryForm form = new TimesheetEntryForm();
            form.setWorkDate(defaultEntryDate(sheet));
            model.addAttribute("entryForm", form);
        }
        populate(model, sheet);
        return "me/timesheet";
    }

    @PostMapping("/entries")
    public String addEntry(
            @Valid @ModelAttribute("entryForm") TimesheetEntryForm form,
            BindingResult result,
            Model model,
            RedirectAttributes redirectAttributes) {
        LocalDate week = form.getWorkDate() != null ? form.getWorkDate() : timesheetService.today();

        if (result.hasErrors()) {
            populate(model, timesheetService.getMyWeek(week));
            return "me/timesheet";
        }
        try {
            var entry = timesheetService.addMyEntry(form.toRequest());
            redirectAttributes.addFlashAttribute("successMessage",
                    "Logged " + entry.hoursText() + "h on " + entry.projectCode() + " for " + entry.workDate() + ".");
            // Keep the user's last choices so logging the next day is quick
            TimesheetEntryForm next = new TimesheetEntryForm();
            next.setProjectId(form.getProjectId());
            next.setWorkLocation(form.getWorkLocation());
            next.setBillingType(form.getBillingType());
            next.setHours(form.getHours());
            next.setWorkDate(nextWorkday(form.getWorkDate()));
            redirectAttributes.addFlashAttribute("entryForm", next);
            return "redirect:/ui/me/timesheet?week=" + TimesheetService.weekStartOf(week);
        } catch (IllegalArgumentException | InvalidStateException | ResourceNotFoundException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            populate(model, timesheetService.getMyWeek(week));
            return "me/timesheet";
        }
    }

    @PostMapping("/entries/{id}/delete")
    public String deleteEntry(
            @PathVariable Long id,
            @RequestParam("week") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate week,
            RedirectAttributes redirectAttributes) {
        try {
            timesheetService.deleteMyEntry(id);
            redirectAttributes.addFlashAttribute("successMessage", "Entry removed.");
        } catch (InvalidStateException | ResourceNotFoundException | AccessDeniedException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/ui/me/timesheet?week=" + TimesheetService.weekStartOf(week);
    }

    @PostMapping("/submit")
    public String submitWeek(
            @RequestParam("week") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate week,
            RedirectAttributes redirectAttributes) {
        try {
            TimesheetWeekResponse submitted = timesheetService.submitMyWeek(week);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Week submitted for approval: " + submitted.totals().totalText() + " hours.");
        } catch (InvalidStateException | IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/ui/me/timesheet?week=" + TimesheetService.weekStartOf(week);
    }

    private void populate(Model model, TimesheetWeekResponse sheet) {
        model.addAttribute("sheet", sheet);
        model.addAttribute("projects", projectService.getActiveProjects());
        model.addAttribute("workLocations", WorkLocation.values());
        model.addAttribute("billingTypes", BillingType.values());
        model.addAttribute("today", timesheetService.today());
        model.addAttribute("currentWeekStart", TimesheetService.weekStartOf(timesheetService.today()));
    }

    /** Today if it falls in the viewed week, otherwise that week's Monday. */
    private LocalDate defaultEntryDate(TimesheetWeekResponse sheet) {
        LocalDate today = timesheetService.today();
        if (!today.isBefore(sheet.weekStart()) && !today.isAfter(sheet.weekEnd())) {
            return today;
        }
        return sheet.weekStart();
    }

    private LocalDate nextWorkday(LocalDate date) {
        LocalDate next = date.plusDays(1);
        LocalDate today = timesheetService.today();
        while (next.getDayOfWeek().getValue() >= 6) {
            next = next.plusDays(1);
        }
        return next.isAfter(today) ? date : next;
    }
}
