package employee.managment.employee;

import employee.managment.auth.Role;
import employee.managment.auth.SecurityConfig;
import employee.managment.common.exception.GlobalExceptionHandler;
import employee.managment.common.exception.InvalidStateException;
import employee.managment.common.exception.ResourceNotFoundException;
import employee.managment.common.exception.UiExceptionHandler;
import employee.managment.employee.dto.CreatedEmployeeResponse;
import employee.managment.employee.dto.EmployeeResponse;
import employee.managment.timesheet.TimesheetService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = {HrEmployeeRestController.class, HrEmployeePageController.class})
@Import({GlobalExceptionHandler.class, UiExceptionHandler.class, SecurityConfig.class})
class HrEmployeeControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private EmployeeService employeeService;

    @MockitoBean
    private TimesheetService timesheetService;

    @BeforeEach
    void stubClock() {
        when(timesheetService.today()).thenReturn(LocalDate.of(2026, 12, 1));
    }

    @Test
    @WithMockUser(username = "hr@company.com", roles = "HR")
    void restCreateEmployeeReturns201WithLocationHeaderAndTemporaryPassword() throws Exception {
        EmployeeResponse emp = sampleResponse(10L, EmployeeStatus.ONBOARDING, null);
        CreatedEmployeeResponse created = new CreatedEmployeeResponse(
                emp, "aarav@company.com", Role.EMPLOYEE, "TmpPass@9876", true
        );
        when(employeeService.createEmployee(any())).thenReturn(created);

        String payload = """
                {
                  "employeeCode": 501,
                  "firstName": "Aarav",
                  "lastName": "Sharma",
                  "email": "aarav@company.com",
                  "phoneNo": "9876543210",
                  "department": "Engineering",
                  "designation": "Software Engineer",
                  "salary": 85000.00,
                  "joiningDate": "2025-01-15"
                }
                """;

        mockMvc.perform(post("/api/hr/employees")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/hr/employees/10")))
                .andExpect(jsonPath("$.employee.employeeId").value(10))
                .andExpect(jsonPath("$.employee.status").value("ONBOARDING"))
                .andExpect(jsonPath("$.temporaryPassword").value("TmpPass@9876"))
                .andExpect(jsonPath("$.mustChangePassword").value(true));
    }

    @Test
    @WithMockUser(username = "hr@company.com", roles = "HR")
    void restTransitionStatusReturns200Or409() throws Exception {
        EmployeeResponse active = sampleResponse(10L, EmployeeStatus.ACTIVE, null);
        when(employeeService.transitionStatus(10L, EmployeeStatus.ACTIVE)).thenReturn(active);
        when(employeeService.transitionStatus(eq(10L), eq(EmployeeStatus.EXITED)))
                .thenThrow(new InvalidStateException("Cannot transition employee status from ONBOARDING to EXITED"));

        mockMvc.perform(patch("/api/hr/employees/10/status")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "ACTIVE"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        mockMvc.perform(patch("/api/hr/employees/10/status")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "EXITED"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value(containsString("ONBOARDING to EXITED")));
    }

    @Test
    @WithMockUser(username = "hr@company.com", roles = "HR")
    void restValidationErrorReturnsStructuredApiErrorResponse() throws Exception {
        String invalidPayload = """
                {
                  "employeeCode": 501,
                  "firstName": "",
                  "email": "not-an-email",
                  "phoneNo": "12345",
                  "department": "Engineering",
                  "designation": "Engineer",
                  "salary": -50,
                  "joiningDate": "2025-01-15"
                }
                """;

        mockMvc.perform(post("/api/hr/employees")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidPayload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    @WithMockUser(username = "hr@company.com", roles = "HR")
    void restNotFoundAndInvalidStateReturnApiErrorResponse() throws Exception {
        when(employeeService.getEmployeeById(999L))
                .thenThrow(new ResourceNotFoundException("Employee with id 999 not found"));
        when(employeeService.deactivateEmployee(10L))
                .thenThrow(new InvalidStateException("Employee with id 10 is already exited"));

        mockMvc.perform(get("/api/hr/employees/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Employee with id 999 not found"));

        mockMvc.perform(delete("/api/hr/employees/10").with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("Employee with id 10 is already exited"));
    }

    @Test
    @WithMockUser(username = "hr@company.com", roles = "HR")
    void uiListAndViewRenderThymeleafTemplates() throws Exception {
        EmployeeResponse emp = sampleResponse(10L, EmployeeStatus.ONBOARDING, null);
        when(employeeService.searchEmployees(null)).thenReturn(List.of(emp));
        when(employeeService.getEmployeeById(10L)).thenReturn(emp);
        when(employeeService.getEmployeeAccountSummary(10L)).thenReturn(Optional.empty());

        mockMvc.perform(get("/ui/hr/employees"))
                .andExpect(status().isOk())
                .andExpect(view().name("employees/list"))
                .andExpect(content().string(containsString("Aarav Sharma")))
                .andExpect(content().string(containsString("Onboarding")));

        mockMvc.perform(get("/ui/hr/employees/10"))
                .andExpect(status().isOk())
                .andExpect(view().name("employees/view"))
                .andExpect(content().string(containsString("aarav@company.com")))
                .andExpect(content().string(containsString("Move to Active")));
    }

    @Test
    @WithMockUser(username = "hr@company.com", roles = "HR")
    void uiNotFoundRendersHtmlErrorPageInsteadOfJson() throws Exception {
        when(employeeService.getEmployeeById(999L))
                .thenThrow(new ResourceNotFoundException("Employee with id 999 not found"));

        mockMvc.perform(get("/ui/hr/employees/999"))
                .andExpect(status().isNotFound())
                .andExpect(view().name("error/error"))
                .andExpect(content().string(containsString("Employee with id 999 not found")));
    }

    private EmployeeResponse sampleResponse(Long id, EmployeeStatus status, LocalDate exitDate) {
        return new EmployeeResponse(
                id, 501, "Aarav", "Sharma", "aarav@company.com", "9876543210",
                "Engineering", "Software Engineer", new BigDecimal("85000.00"),
                LocalDate.of(2025, 1, 15), status, null, null, exitDate,
                LocalDateTime.of(2025, 1, 15, 9, 30), LocalDateTime.of(2025, 1, 15, 9, 30)
        );
    }
}
