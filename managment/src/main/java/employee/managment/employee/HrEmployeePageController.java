package employee.managment.employee;

import employee.managment.common.exception.DuplicateFieldException;
import employee.managment.common.exception.InvalidStateException;
import employee.managment.common.exception.ResourceNotFoundException;
import employee.managment.employee.dto.EmployeeForm;
import employee.managment.employee.dto.EmployeeResponse;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/ui/hr/employees")
public class HrEmployeePageController {

    private final EmployeeService employeeService;

    public HrEmployeePageController(EmployeeService employeeService) {
        this.employeeService = employeeService;
    }

    @GetMapping
    public String listEmployees(
            @RequestParam(value = "keyword", required = false) String keyword,
            Model model) {
        model.addAttribute("employees", employeeService.searchEmployees(keyword));
        model.addAttribute("keyword", keyword != null ? keyword : "");
        return "employees/list";
    }

    @GetMapping("/new")
    public String showAddForm(Model model) {
        model.addAttribute("employee", new EmployeeForm());
        model.addAttribute("isEdit", false);
        model.addAttribute("managers", employeeService.getAvailableManagers(null));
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

        try {
            employeeService.createEmployee(form.toCreateRequest());
        } catch (DuplicateFieldException ex) {
            result.rejectValue(ex.getField(), "duplicate", ex.getMessage());
        } catch (ResourceNotFoundException | InvalidStateException | IllegalArgumentException ex) {
            result.rejectValue("managerId", "invalid", ex.getMessage());
        }

        if (result.hasErrors()) {
            populateFormModel(model, false, null);
            return "employees/form";
        }

        redirectAttributes.addFlashAttribute(
                "successMessage",
                "Employee created successfully with status Onboarding."
        );
        return "redirect:/ui/hr/employees";
    }

    @GetMapping("/{id}")
    public String viewEmployee(@PathVariable Long id, Model model) {
        model.addAttribute("employee", employeeService.getEmployeeById(id));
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
        return "redirect:/ui/hr/employees";
    }

    @PostMapping("/{id}/deactivate")
    public String deactivateEmployee(
            @PathVariable Long id,
            RedirectAttributes redirectAttributes) {
        try {
            employeeService.deactivateEmployee(id);
            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Employee marked as Exited. Historical record has been retained."
            );
        } catch (InvalidStateException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/ui/hr/employees";
    }

    private void populateFormModel(Model model, boolean isEdit, Long excludeEmployeeId) {
        model.addAttribute("isEdit", isEdit);
        model.addAttribute("managers", employeeService.getAvailableManagers(excludeEmployeeId));
    }
}
