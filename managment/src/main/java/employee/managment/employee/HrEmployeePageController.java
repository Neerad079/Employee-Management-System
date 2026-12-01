package employee.managment.employee;

import employee.managment.auth.Role;
import employee.managment.common.exception.DuplicateFieldException;
import employee.managment.common.exception.InvalidStateException;
import employee.managment.common.exception.ResourceNotFoundException;
import employee.managment.employee.dto.CreatedEmployeeResponse;
import employee.managment.employee.dto.EmployeeForm;
import employee.managment.employee.dto.EmployeeResponse;
import employee.managment.timesheet.TimesheetService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.YearMonth;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/ui/hr/employees")
public class HrEmployeePageController {

    private final EmployeeService employeeService;
    private final TimesheetService timesheetService;

    public HrEmployeePageController(EmployeeService employeeService, TimesheetService timesheetService) {
        this.employeeService = employeeService;
        this.timesheetService = timesheetService;
    }

    /**
     * Slim directory: name + lifecycle status only. Full details live on the profile page.
     * Status chips filter the (already keyword-searched) list and show per-status counts.
     */
    @GetMapping
    public String listEmployees(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "status", required = false) EmployeeStatus status,
            Model model) {
        List<EmployeeResponse> matches = employeeService.searchEmployees(keyword);

        Map<EmployeeStatus, Long> statusCounts = new EnumMap<>(EmployeeStatus.class);
        for (EmployeeStatus s : EmployeeStatus.values()) {
            statusCounts.put(s, 0L);
        }
        matches.forEach(e -> statusCounts.merge(e.status(), 1L, Long::sum));

        List<EmployeeResponse> visible = status == null
                ? matches
                : matches.stream().filter(e -> e.status() == status).toList();

        model.addAttribute("employees", visible);
        model.addAttribute("totalCount", matches.size());
        model.addAttribute("statusCounts", statusCounts);
        model.addAttribute("statuses", EmployeeStatus.values());
        model.addAttribute("selectedStatus", status);
        model.addAttribute("keyword", keyword != null ? keyword : "");
        return "employees/list";
    }

    @GetMapping("/new")
    public String showAddForm(Model model) {
        model.addAttribute("employee", new EmployeeForm());
        populateFormModel(model, false, null);
        return "employees/form";
    }

    @PostMapping
    public String createEmployee(
            @Valid @ModelAttribute("employee") EmployeeForm form,
            BindingResult result,
            Model model,
            RedirectAttributes redirectAttributes) {
        if (result.hasErrors()) {
            populateFormModel(model, false, null);
            return "employees/form";
        }

        CreatedEmployeeResponse created;
        try {
            created = employeeService.createEmployee(form.toCreateRequest());
        } catch (DuplicateFieldException ex) {
            result.rejectValue(ex.getField(), "duplicate", ex.getMessage());
            populateFormModel(model, false, null);
            return "employees/form";
        } catch (ResourceNotFoundException | InvalidStateException | IllegalArgumentException ex) {
            result.rejectValue("managerId", "invalid", ex.getMessage());
            populateFormModel(model, false, null);
            return "employees/form";
        }

        redirectAttributes.addFlashAttribute(
                "successMessage",
                "Employee created in Onboarding status and login account provisioned."
        );
        redirectAttributes.addFlashAttribute("createdAccountEmail", created.accountEmail());
        redirectAttributes.addFlashAttribute("temporaryPassword", created.temporaryPassword());
        return "redirect:/ui/hr/employees/" + created.employee().employeeId();
    }

    @GetMapping("/{id}")
    public String viewEmployee(@PathVariable Long id, Model model) {
        EmployeeResponse employee = employeeService.getEmployeeById(id);
        model.addAttribute("employee", employee);
        model.addAttribute("accountSummary", employeeService.getEmployeeAccountSummary(id).orElse(null));
        model.addAttribute("allowedNextStatuses", employee.status().allowedNextStatuses());
        YearMonth thisMonth = YearMonth.from(timesheetService.today());
        model.addAttribute("hoursThisMonth", timesheetService.getEmployeeMonthSummary(id, thisMonth));
        model.addAttribute("hoursLastMonth", timesheetService.getEmployeeMonthSummary(id, thisMonth.minusMonths(1)));
        return "employees/view";
    }

    @GetMapping("/{id}/edit")
    public String showEditForm(
            @PathVariable Long id,
            Model model,
            RedirectAttributes redirectAttributes) {
        EmployeeResponse employee = employeeService.getEmployeeById(id);
        if (employee.status() == EmployeeStatus.EXITED) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    "Exited employee records are read-only and cannot be edited."
            );
            return "redirect:/ui/hr/employees/" + id;
        }

        model.addAttribute("employee", EmployeeForm.fromResponse(employee));
        populateFormModel(model, true, id);
        return "employees/form";
    }

    @PostMapping("/{id}/edit")
    public String updateEmployee(
            @PathVariable Long id,
            @Valid @ModelAttribute("employee") EmployeeForm form,
            BindingResult result,
            Model model,
            RedirectAttributes redirectAttributes) {
        form.setEmployeeId(id);

        if (result.hasErrors()) {
            populateFormModel(model, true, id);
            return "employees/form";
        }

        try {
            employeeService.updateEmployee(id, form.toUpdateRequest());
        } catch (DuplicateFieldException ex) {
            result.rejectValue(ex.getField(), "duplicate", ex.getMessage());
        } catch (IllegalArgumentException | ResourceNotFoundException ex) {
            result.rejectValue("managerId", "invalid", ex.getMessage());
        } catch (InvalidStateException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/ui/hr/employees/" + id;
        }

        if (result.hasErrors()) {
            populateFormModel(model, true, id);
            return "employees/form";
        }

        redirectAttributes.addFlashAttribute("successMessage", "Employee updated successfully.");
        return "redirect:/ui/hr/employees/" + id;
    }

    @PostMapping("/{id}/status")
    public String transitionStatus(
            @PathVariable Long id,
            @RequestParam("status") EmployeeStatus targetStatus,
            RedirectAttributes redirectAttributes) {
        try {
            EmployeeResponse updated = employeeService.transitionStatus(id, targetStatus);
            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Employee status updated to " + updated.status().getDisplayName() + "."
            );
        } catch (InvalidStateException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/ui/hr/employees/" + id;
    }

    @PostMapping("/{id}/deactivate")
    public String deactivateEmployee(
            @PathVariable Long id,
            RedirectAttributes redirectAttributes) {
        try {
            employeeService.deactivateEmployee(id);
            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Employee marked as Exited, account disabled, and historical record retained."
            );
        } catch (InvalidStateException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/ui/hr/employees";
    }

    private void populateFormModel(Model model, boolean isEdit, Long excludeEmployeeId) {
        model.addAttribute("isEdit", isEdit);
        model.addAttribute("managers", employeeService.getAvailableManagers(excludeEmployeeId));
        model.addAttribute("roles", Role.values());
    }
}
