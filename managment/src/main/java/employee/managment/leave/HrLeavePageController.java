package employee.managment.leave;

import employee.managment.common.exception.DuplicateFieldException;
import employee.managment.common.exception.InsufficientBalanceException;
import employee.managment.common.exception.InvalidStateException;
import employee.managment.common.exception.ResourceNotFoundException;
import employee.managment.employee.EmployeeService;
import employee.managment.leave.dto.*;
import jakarta.validation.Valid;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.util.List;

@Controller
@RequestMapping("/ui/hr")
public class HrLeavePageController {

    private final HolidayService holidayService;
    private final LeaveTypeService leaveTypeService;
    private final LeaveBalanceService leaveBalanceService;
    private final LeaveRequestService leaveRequestService;
    private final EmployeeService employeeService;

    public HrLeavePageController(
            HolidayService holidayService,
            LeaveTypeService leaveTypeService,
            LeaveBalanceService leaveBalanceService,
            LeaveRequestService leaveRequestService,
            EmployeeService employeeService) {
        this.holidayService = holidayService;
        this.leaveTypeService = leaveTypeService;
        this.leaveBalanceService = leaveBalanceService;
        this.leaveRequestService = leaveRequestService;
        this.employeeService = employeeService;
    }

    // ==================== Holidays ====================

    @GetMapping("/holidays")
    public String holidaysPage(
            @RequestParam(value = "year", required = false) Integer year,
            Model model) {
        int selectedYear = year != null ? year : LocalDate.now().getYear();
        model.addAttribute("selectedYear", selectedYear);
        model.addAttribute("holidays", holidayService.getHolidaysForYear(selectedYear));
        if (!model.containsAttribute("holidayForm")) {
            model.addAttribute("holidayForm", new HolidayForm());
        }
        return "hr/holidays";
    }

    @PostMapping("/holidays")
    public String createHoliday(
            @Valid @ModelAttribute("holidayForm") HolidayForm form,
            BindingResult result,
            @RequestParam(value = "year", required = false) Integer year,
            Model model,
            RedirectAttributes redirectAttributes) {
        int selectedYear = form.getHolidayDate() != null
                ? form.getHolidayDate().getYear()
                : (year != null ? year : LocalDate.now().getYear());

        if (result.hasErrors()) {
            model.addAttribute("selectedYear", selectedYear);
            model.addAttribute("holidays", holidayService.getHolidaysForYear(selectedYear));
            return "hr/holidays";
        }

        try {
            holidayService.createHoliday(form.toRequest());
        } catch (DuplicateFieldException ex) {
            result.rejectValue(ex.getField(), "duplicate", ex.getMessage());
            model.addAttribute("selectedYear", selectedYear);
            model.addAttribute("holidays", holidayService.getHolidaysForYear(selectedYear));
            return "hr/holidays";
        }

        redirectAttributes.addFlashAttribute("successMessage", "Holiday added to calendar.");
        return "redirect:/ui/hr/holidays?year=" + selectedYear;
    }

    @PostMapping("/holidays/{id}/edit")
    public String updateHoliday(
            @PathVariable Long id,
            @Valid @ModelAttribute HolidayForm form,
            BindingResult result,
            RedirectAttributes redirectAttributes) {
        int selectedYear = form.getHolidayDate() != null
                ? form.getHolidayDate().getYear()
                : LocalDate.now().getYear();

        if (result.hasErrors()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Holiday date and name are required.");
            return "redirect:/ui/hr/holidays?year=" + selectedYear;
        }

        try {
            holidayService.updateHoliday(id, form.toRequest());
            redirectAttributes.addFlashAttribute("successMessage", "Holiday updated.");
        } catch (DuplicateFieldException | ResourceNotFoundException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/ui/hr/holidays?year=" + selectedYear;
    }

    @PostMapping("/holidays/{id}/delete")
    public String deleteHoliday(
            @PathVariable Long id,
            @RequestParam(value = "year", required = false) Integer year,
            RedirectAttributes redirectAttributes) {
        int selectedYear = year != null ? year : LocalDate.now().getYear();
        try {
            holidayService.deleteHoliday(id);
            redirectAttributes.addFlashAttribute("successMessage", "Holiday removed from calendar.");
        } catch (ResourceNotFoundException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/ui/hr/holidays?year=" + selectedYear;
    }

    // ==================== Leave Types & Balances ====================

    @GetMapping("/leave-types")
    public String leaveTypesAndBalancesPage(
            @RequestParam(value = "year", required = false) Integer year,
            Model model) {
        int selectedYear = year != null ? year : LocalDate.now().getYear();
        populateLeaveTypesModel(model, selectedYear);
        if (!model.containsAttribute("leaveTypeForm")) {
            model.addAttribute("leaveTypeForm", new LeaveTypeForm());
        }
        if (!model.containsAttribute("allocateForm")) {
            AllocateBalanceForm allocateForm = new AllocateBalanceForm();
            allocateForm.setYear(selectedYear);
            model.addAttribute("allocateForm", allocateForm);
        }
        if (!model.containsAttribute("bulkGrantForm")) {
            BulkGrantForm bulkGrantForm = new BulkGrantForm();
            bulkGrantForm.setYear(selectedYear);
            model.addAttribute("bulkGrantForm", bulkGrantForm);
        }
        return "hr/leave-types";
    }

    @PostMapping("/leave-types")
    public String createLeaveType(
            @Valid @ModelAttribute("leaveTypeForm") LeaveTypeForm form,
            BindingResult result,
            @RequestParam(value = "year", required = false) Integer year,
            Model model,
            RedirectAttributes redirectAttributes) {
        int selectedYear = year != null ? year : LocalDate.now().getYear();
        if (result.hasErrors()) {
            populateLeaveTypesModel(model, selectedYear);
            model.addAttribute("allocateForm", new AllocateBalanceForm());
            model.addAttribute("bulkGrantForm", new BulkGrantForm());
            return "hr/leave-types";
        }

        try {
            leaveTypeService.createLeaveType(form.toRequest());
        } catch (DuplicateFieldException ex) {
            result.rejectValue(ex.getField(), "duplicate", ex.getMessage());
            populateLeaveTypesModel(model, selectedYear);
            model.addAttribute("allocateForm", new AllocateBalanceForm());
            model.addAttribute("bulkGrantForm", new BulkGrantForm());
            return "hr/leave-types";
        }

        redirectAttributes.addFlashAttribute("successMessage", "Leave type created.");
        return "redirect:/ui/hr/leave-types?year=" + selectedYear;
    }

    @PostMapping("/leave-types/{id}/edit")
    public String updateLeaveType(
            @PathVariable Long id,
            @Valid @ModelAttribute LeaveTypeForm form,
            BindingResult result,
            @RequestParam(value = "year", required = false) Integer year,
            RedirectAttributes redirectAttributes) {
        int selectedYear = year != null ? year : LocalDate.now().getYear();
        if (result.hasErrors()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Valid leave type name and non-negative quota are required.");
            return "redirect:/ui/hr/leave-types?year=" + selectedYear;
        }
        try {
            leaveTypeService.updateLeaveType(id, form.toRequest());
            redirectAttributes.addFlashAttribute("successMessage", "Leave type updated.");
        } catch (DuplicateFieldException | ResourceNotFoundException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/ui/hr/leave-types?year=" + selectedYear;
    }

    @PostMapping("/leave-types/{id}/delete")
    public String deleteLeaveType(
            @PathVariable Long id,
            @RequestParam(value = "year", required = false) Integer year,
            RedirectAttributes redirectAttributes) {
        int selectedYear = year != null ? year : LocalDate.now().getYear();
        try {
            leaveTypeService.deleteLeaveType(id);
            redirectAttributes.addFlashAttribute("successMessage", "Leave type deleted.");
        } catch (InvalidStateException | ResourceNotFoundException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/ui/hr/leave-types?year=" + selectedYear;
    }

    @PostMapping("/leave-balances/allocate")
    public String allocateBalance(
            @Valid @ModelAttribute("allocateForm") AllocateBalanceForm form,
            BindingResult result,
            RedirectAttributes redirectAttributes) {
        int selectedYear = form.getYear() != null ? form.getYear() : LocalDate.now().getYear();
        if (result.hasErrors()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Balance not saved. " + describeErrors(result));
            return "redirect:/ui/hr/leave-types?year=" + selectedYear;
        }

        try {
            leaveBalanceService.allocateOrAdjustBalance(form.toRequest());
            redirectAttributes.addFlashAttribute("successMessage", "Employee leave balance updated.");
        } catch (InvalidStateException | ResourceNotFoundException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/ui/hr/leave-types?year=" + selectedYear;
    }

    @PostMapping("/leave-balances/bulk-grant")
    public String bulkGrantBalance(
            @Valid @ModelAttribute("bulkGrantForm") BulkGrantForm form,
            BindingResult result,
            RedirectAttributes redirectAttributes) {
        int selectedYear = form.getYear() != null ? form.getYear() : LocalDate.now().getYear();
        if (result.hasErrors()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Nothing granted. " + describeErrors(result));
            return "redirect:/ui/hr/leave-types?year=" + selectedYear;
        }

        try {
            List<LeaveBalanceResponse> granted = leaveBalanceService.bulkGrantToActiveEmployees(form.toRequest());
            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Granted " + form.getDays() + " day(s) to " + granted.size() + " ACTIVE employee(s) for " + selectedYear + "."
            );
        } catch (ResourceNotFoundException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/ui/hr/leave-types?year=" + selectedYear;
    }

    // ==================== Leave Approval Queue ====================

    @GetMapping("/leaves")
    public String leaveQueuePage(
            @RequestParam(value = "status", required = false, defaultValue = "PENDING") String statusFilter,
            Model model) {
        LeaveStatus parsedStatus = "ALL".equalsIgnoreCase(statusFilter)
                ? null
                : parseLeaveStatus(statusFilter);
        model.addAttribute("selectedStatus", parsedStatus != null ? parsedStatus.name() : "ALL");
        model.addAttribute("requests", leaveRequestService.getRequests(parsedStatus));
        model.addAttribute("pendingCount", leaveRequestService.getPendingRequests().size());
        return "hr/leaves";
    }

    @PostMapping("/leaves/{id}/approve")
    public String approveLeave(
            @PathVariable Long id,
            @RequestParam(value = "comment", required = false) String comment,
            @RequestParam(value = "returnStatus", required = false, defaultValue = "PENDING") String returnStatus,
            RedirectAttributes redirectAttributes) {
        try {
            leaveRequestService.approveLeaveRequest(id, comment);
            redirectAttributes.addFlashAttribute("successMessage", "Leave request #" + id + " approved and balance deducted.");
        } catch (InsufficientBalanceException | InvalidStateException | ResourceNotFoundException | AccessDeniedException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/ui/hr/leaves?status=" + returnStatus;
    }

    @PostMapping("/leaves/{id}/reject")
    public String rejectLeave(
            @PathVariable Long id,
            @RequestParam(value = "comment", required = false) String comment,
            @RequestParam(value = "returnStatus", required = false, defaultValue = "PENDING") String returnStatus,
            RedirectAttributes redirectAttributes) {
        try {
            leaveRequestService.rejectLeaveRequest(id, comment);
            redirectAttributes.addFlashAttribute("successMessage", "Leave request #" + id + " rejected.");
        } catch (IllegalArgumentException | InvalidStateException | ResourceNotFoundException | AccessDeniedException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/ui/hr/leaves?status=" + returnStatus;
    }

    private void populateLeaveTypesModel(Model model, int selectedYear) {
        model.addAttribute("selectedYear", selectedYear);
        model.addAttribute("leaveTypes", leaveTypeService.getAllLeaveTypes());
        model.addAttribute("balances", leaveBalanceService.getBalancesForYear(selectedYear));
        model.addAttribute("employees", employeeService.getAvailableManagers(null));
    }

    private LeaveStatus parseLeaveStatus(String raw) {
        try {
            return LeaveStatus.valueOf(raw.toUpperCase());
        } catch (IllegalArgumentException ex) {
            return LeaveStatus.PENDING;
        }
    }

    /** Turns field errors into one readable sentence for a flash message, e.g. "Allocated days can't be negative." */
    private static String describeErrors(BindingResult result) {
        return result.getFieldErrors().stream()
                .map(error -> error.getDefaultMessage() != null ? error.getDefaultMessage() : error.getField() + " is invalid")
                .distinct()
                .map(message -> message.endsWith(".") ? message : message + ".")
                .collect(java.util.stream.Collectors.joining(" "));
    }
}
