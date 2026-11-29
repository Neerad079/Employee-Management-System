package employee.managment.leave;

import employee.managment.common.exception.InsufficientBalanceException;
import employee.managment.common.exception.InvalidStateException;
import employee.managment.common.exception.ResourceNotFoundException;
import employee.managment.leave.dto.ApplyLeaveForm;
import jakarta.validation.Valid;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;

@Controller
@RequestMapping("/ui/me/leaves")
public class MeLeavePageController {

    private final LeaveBalanceService leaveBalanceService;
    private final LeaveRequestService leaveRequestService;
    private final LeaveTypeService leaveTypeService;
    private final HolidayService holidayService;

    public MeLeavePageController(
            LeaveBalanceService leaveBalanceService,
            LeaveRequestService leaveRequestService,
            LeaveTypeService leaveTypeService,
            HolidayService holidayService) {
        this.leaveBalanceService = leaveBalanceService;
        this.leaveRequestService = leaveRequestService;
        this.leaveTypeService = leaveTypeService;
        this.holidayService = holidayService;
    }

    @GetMapping
    public String myLeavesPage(
            @RequestParam(value = "year", required = false) Integer year,
            Model model) {
        int selectedYear = year != null ? year : LocalDate.now().getYear();
        populateModel(model, selectedYear);
        if (!model.containsAttribute("leaveForm")) {
            model.addAttribute("leaveForm", new ApplyLeaveForm());
        }
        return "me/leaves";
    }

    @PostMapping
    public String applyForLeave(
            @Valid @ModelAttribute("leaveForm") ApplyLeaveForm form,
            BindingResult result,
            Model model,
            RedirectAttributes redirectAttributes) {
        int selectedYear = form.getStartDate() != null
                ? form.getStartDate().getYear()
                : LocalDate.now().getYear();

        if (result.hasErrors()) {
            populateModel(model, selectedYear);
            return "me/leaves";
        }

        try {
            var created = leaveRequestService.applyForLeave(form.toRequest());
            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Leave request submitted for " + created.days() + " working day(s) ("
                            + created.startDate() + " to " + created.endDate() + ")."
            );
            return "redirect:/ui/me/leaves?year=" + selectedYear;
        } catch (IllegalArgumentException | InsufficientBalanceException | InvalidStateException | ResourceNotFoundException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            populateModel(model, selectedYear);
            return "me/leaves";
        }
    }

    @PostMapping("/{id}/cancel")
    public String cancelLeave(
            @PathVariable Long id,
            RedirectAttributes redirectAttributes) {
        try {
            leaveRequestService.cancelMyLeaveRequest(id);
            redirectAttributes.addFlashAttribute("successMessage", "Leave request #" + id + " cancelled.");
        } catch (InvalidStateException | ResourceNotFoundException | AccessDeniedException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/ui/me/leaves";
    }

    private void populateModel(Model model, int selectedYear) {
        model.addAttribute("selectedYear", selectedYear);
        model.addAttribute("balances", leaveBalanceService.getMyBalances(selectedYear));
        model.addAttribute("requests", leaveRequestService.getMyLeaveRequests());
        model.addAttribute("leaveTypes", leaveTypeService.getAllLeaveTypes());
        model.addAttribute("holidays", holidayService.getHolidaysForYear(selectedYear));
    }
}
