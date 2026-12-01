package employee.managment;

import employee.managment.audit.AuditAction;
import employee.managment.audit.AuditLog;
import employee.managment.audit.AuditLogRepository;
import employee.managment.auth.Role;
import employee.managment.auth.UserAccount;
import employee.managment.auth.UserAccountRepository;
import employee.managment.employee.Employee;
import employee.managment.employee.EmployeeRepository;
import employee.managment.employee.EmployeeStatus;
import employee.managment.leave.Holiday;
import employee.managment.leave.HolidayRepository;
import employee.managment.leave.LeaveBalance;
import employee.managment.leave.LeaveBalanceRepository;
import employee.managment.leave.LeaveRequest;
import employee.managment.leave.LeaveRequestRepository;
import employee.managment.leave.LeaveStatus;
import employee.managment.leave.LeaveType;
import employee.managment.leave.LeaveTypeRepository;
import employee.managment.onboarding.OnboardingTaskRepository;
import employee.managment.separation.ExitTaskRepository;
import employee.managment.separation.SeparationRequestRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class Phase6PolishIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private AuditLogRepository auditLogRepository;
    @Autowired private ExitTaskRepository exitTaskRepository;
    @Autowired private SeparationRequestRepository separationRepository;
    @Autowired private LeaveRequestRepository leaveRequestRepository;
    @Autowired private LeaveBalanceRepository leaveBalanceRepository;
    @Autowired private LeaveTypeRepository leaveTypeRepository;
    @Autowired private HolidayRepository holidayRepository;
    @Autowired private OnboardingTaskRepository onboardingTaskRepository;
    @Autowired private UserAccountRepository userAccountRepository;
    @Autowired private EmployeeRepository employeeRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private Employee activeEmp;
    private LeaveType annualLeave;

    @BeforeEach
    void setUp() {
        cleanAll();

        userAccountRepository.save(UserAccount.builder()
                .email("hr@company.com")
                .passwordHash(passwordEncoder.encode("HrPass@123"))
                .role(Role.HR)
                .enabled(true)
                .mustChangePassword(false)
                .build());

        activeEmp = employeeRepository.save(Employee.builder()
                .employeeCode(980).firstName("Meera").lastName("Kapoor").email("meera@company.com")
                .phoneNo("9876543210").department("Engineering").designation("QA Lead")
                .salary(new BigDecimal("95000.00")).joiningDate(LocalDate.of(2024, 3, 1))
                .status(EmployeeStatus.ACTIVE).build());

        userAccountRepository.save(UserAccount.builder()
                .email("meera@company.com")
                .passwordHash(passwordEncoder.encode("EmpPass@123"))
                .role(Role.EMPLOYEE)
                .enabled(true)
                .mustChangePassword(false)
                .employee(activeEmp)
                .build());

        annualLeave = leaveTypeRepository.save(LeaveType.builder()
                .name("Phase6 Annual").yearlyQuota(15).carryForward(false).build());

        leaveBalanceRepository.save(LeaveBalance.builder()
                .employee(activeEmp).leaveType(annualLeave)
                .year(LocalDate.now().getYear()).allocated(15).used(2).build());

        holidayRepository.save(Holiday.builder()
                .holidayDate(LocalDate.now().plusDays(10)).name("Company Founder Day").build());
    }

    @AfterEach
    void tearDown() {
        cleanAll();
    }

    private void cleanAll() {
        auditLogRepository.deleteAll();
        exitTaskRepository.deleteAll();
        separationRepository.deleteAll();
        leaveRequestRepository.deleteAll();
        leaveBalanceRepository.deleteAll();
        leaveTypeRepository.deleteAll();
        holidayRepository.deleteAll();
        onboardingTaskRepository.deleteAll();
        userAccountRepository.deleteAll();
        employeeRepository.deleteAll();
    }

    @Test
    void recordsLoginSuccessFailureAndLifecycleActionsInAuditLogAndExposesDashboards() throws Exception {
        // 1. Failed form login records LOGIN_FAILURE
        mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("email", "meera@company.com")
                        .param("password", "WrongPassword"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?error"));

        // 2. Successful form login records LOGIN_SUCCESS
        mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("email", "hr@company.com")
                        .param("password", "HrPass@123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/dashboard"));

        List<AuditLog> authLogs = auditLogRepository.findAll();
        assertThat(authLogs).extracting(AuditLog::getAction)
                .contains(AuditAction.LOGIN_FAILURE, AuditAction.LOGIN_SUCCESS);

        // 3. Employee creates leave request -> HR approves -> records LEAVE_APPROVED audit entry
        LeaveRequest pendingLeave = leaveRequestRepository.save(LeaveRequest.builder()
                .employee(activeEmp)
                .leaveType(annualLeave)
                .startDate(LocalDate.now().plusDays(2))
                .endDate(LocalDate.now().plusDays(3))
                .days(2)
                .reason("Personal work")
                .status(LeaveStatus.PENDING)
                .build());

        mockMvc.perform(post("/api/hr/leave-requests/" + pendingLeave.getId() + "/approve")
                        .with(httpBasic("hr@company.com", "HrPass@123"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"Approved\"}"))
                .andExpect(status().isOk());

        // 4. HR creates new employee -> EMPLOYEE_CREATED audit + ONBOARDING headcount increments
        MvcResult empCreate = mockMvc.perform(post("/api/hr/employees")
                        .with(httpBasic("hr@company.com", "HrPass@123"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "employeeCode": 981,
                                  "firstName": "Rohan",
                                  "lastName": "Iyer",
                                  "email": "rohan.iyer@company.com",
                                  "phoneNo": "9876543219",
                                  "department": "Product",
                                  "designation": "PM",
                                  "salary": 92000.00,
                                  "joiningDate": "2026-01-15",
                                  "role": "EMPLOYEE"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode createdEmpJson = objectMapper.readTree(empCreate.getResponse().getContentAsString());
        long rohanId = createdEmpJson.get("employee").get("employeeId").asLong();
        String tempPass = createdEmpJson.get("temporaryPassword").asString();

        // Rohan logs in and changes temporary password (also records PASSWORD_CHANGED)
        MvcResult rohanLogin = mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("email", "rohan.iyer@company.com")
                        .param("password", tempPass))
                .andExpect(status().is3xxRedirection())
                .andReturn();
        MockHttpSession rohanSession = (MockHttpSession) rohanLogin.getRequest().getSession(false);
        mockMvc.perform(post("/change-password")
                        .session(rohanSession)
                        .with(csrf())
                        .param("currentPassword", tempPass)
                        .param("newPassword", "RohanSecure@2026")
                        .param("confirmPassword", "RohanSecure@2026"))
                .andExpect(status().is3xxRedirection());

        // Also allocate/update balance once -> records LEAVE_BALANCE_UPDATED audit entry
        mockMvc.perform(put("/api/hr/leave-balances")
                        .with(httpBasic("hr@company.com", "HrPass@123"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"employeeId\":" + activeEmp.getEmployeeId()
                                + ",\"leaveTypeId\":" + annualLeave.getId()
                                + ",\"year\":" + LocalDate.now().getYear()
                                + ",\"allocated\":16}"))
                .andExpect(status().isOk());

        // Complete + Verify all onboarding tasks -> ONBOARDING_COMPLETED audit
        MvcResult tasksResult = mockMvc.perform(get("/api/hr/onboarding/employees/" + rohanId + "/tasks")
                        .with(httpBasic("hr@company.com", "HrPass@123")))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode tasks = objectMapper.readTree(tasksResult.getResponse().getContentAsString());
        for (JsonNode task : tasks) {
            long taskId = task.get("id").asLong();
            String owner = task.get("owner").asString();
            if ("EMPLOYEE".equals(owner)) {
                mockMvc.perform(post("/api/me/onboarding/tasks/" + taskId + "/complete")
                                .session(rohanSession)
                                .with(csrf()))
                        .andExpect(status().isOk());
            } else {
                mockMvc.perform(post("/api/hr/onboarding/tasks/" + taskId + "/complete")
                                .with(httpBasic("hr@company.com", "HrPass@123"))
                                .with(csrf()))
                        .andExpect(status().isOk());
            }
            mockMvc.perform(post("/api/hr/onboarding/tasks/" + taskId + "/verify")
                            .with(httpBasic("hr@company.com", "HrPass@123"))
                            .with(csrf()))
                    .andExpect(status().isOk());
        }

        // 5. Verify Audit Log REST API (filtered and unfiltered) and UI
        mockMvc.perform(get("/api/hr/audit-logs")
                        .param("action", "EMPLOYEE_CREATED")
                        .with(httpBasic("hr@company.com", "HrPass@123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].entityType").value("EMPLOYEE"));

        mockMvc.perform(get("/api/hr/audit-logs")
                        .param("action", "LEAVE_BALANCE_UPDATED")
                        .with(httpBasic("hr@company.com", "HrPass@123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));

        mockMvc.perform(get("/api/hr/audit-logs")
                        .param("action", "PASSWORD_CHANGED")
                        .with(httpBasic("hr@company.com", "HrPass@123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));

        mockMvc.perform(get("/api/hr/audit-logs")
                        .param("action", "ONBOARDING_COMPLETED")
                        .with(httpBasic("hr@company.com", "HrPass@123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));

        mockMvc.perform(get("/ui/hr/audit-logs")
                        .with(httpBasic("hr@company.com", "HrPass@123")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Audit Trail")));

        // 6. Verify HR Dashboard API and UI
        mockMvc.perform(get("/api/hr/dashboard")
                        .with(httpBasic("hr@company.com", "HrPass@123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalEmployees").value(2))
                .andExpect(jsonPath("$.activeEmployees").value(2))
                .andExpect(jsonPath("$.pendingLeaveRequests").value(0))
                .andExpect(jsonPath("$.upcomingHolidays[0].name").value("Company Founder Day"))
                .andExpect(jsonPath("$.recentAuditLogs").isArray());

        mockMvc.perform(get("/ui/hr/dashboard")
                        .with(httpBasic("hr@company.com", "HrPass@123")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("HR Overview Dashboard")))
                .andExpect(content().string(containsString("Company Founder Day")));

        // 7. Verify Employee Dashboard API and UI
        mockMvc.perform(get("/api/me/dashboard")
                        .with(httpBasic("meera@company.com", "EmpPass@123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profile.email").value("meera@company.com"))
                .andExpect(jsonPath("$.leaveBalances[0].remaining").value(12))
                .andExpect(jsonPath("$.pendingLeaveRequests").value(0))
                .andExpect(jsonPath("$.upcomingHolidays[0].name").value("Company Founder Day"));

        mockMvc.perform(get("/ui/me/dashboard")
                        .with(httpBasic("meera@company.com", "EmpPass@123")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Meera Kapoor")))
                .andExpect(content().string(containsString("Company Founder Day")));

        // 8. RBAC: EMPLOYEE blocked from HR dashboard and audit log endpoints (403)
        mockMvc.perform(get("/ui/hr/dashboard")
                        .with(httpBasic("meera@company.com", "EmpPass@123")))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/hr/dashboard")
                        .with(httpBasic("meera@company.com", "EmpPass@123")))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/ui/hr/audit-logs")
                        .with(httpBasic("meera@company.com", "EmpPass@123")))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/hr/audit-logs")
                        .with(httpBasic("meera@company.com", "EmpPass@123")))
                .andExpect(status().isForbidden());
    }
}
