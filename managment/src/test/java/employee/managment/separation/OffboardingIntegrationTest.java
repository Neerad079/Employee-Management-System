package employee.managment.separation;

import employee.managment.auth.Role;
import employee.managment.auth.UserAccount;
import employee.managment.auth.UserAccountRepository;
import employee.managment.employee.Employee;
import employee.managment.employee.EmployeeRepository;
import employee.managment.employee.EmployeeStatus;
import employee.managment.leave.LeaveBalance;
import employee.managment.leave.LeaveBalanceRepository;
import employee.managment.leave.LeaveRequest;
import employee.managment.leave.LeaveRequestRepository;
import employee.managment.leave.LeaveStatus;
import employee.managment.leave.LeaveType;
import employee.managment.leave.LeaveTypeRepository;
import employee.managment.onboarding.OnboardingTaskRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OffboardingIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private ExitTaskRepository exitTaskRepository;
    @Autowired private SeparationRequestRepository separationRepository;
    @Autowired private LeaveRequestRepository leaveRequestRepository;
    @Autowired private LeaveBalanceRepository leaveBalanceRepository;
    @Autowired private LeaveTypeRepository leaveTypeRepository;
    @Autowired private OnboardingTaskRepository onboardingTaskRepository;
    @Autowired private UserAccountRepository userAccountRepository;
    @Autowired private EmployeeRepository employeeRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private SessionRegistry sessionRegistry;

    private Employee activeEmp;
    private Employee onboardingEmp;
    private LeaveRequest pendingLeave;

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
                .employeeCode(960).firstName("Nikhil").lastName("Varma").email("nikhil@company.com")
                .phoneNo("9876543210").department("Engineering").designation("Senior Engineer")
                .salary(new BigDecimal("110000.00")).joiningDate(LocalDate.of(2024, 1, 15))
                .status(EmployeeStatus.ACTIVE).build());

        onboardingEmp = employeeRepository.save(Employee.builder()
                .employeeCode(961).firstName("Pooja").lastName("Nair").email("pooja@company.com")
                .phoneNo("9876543211").department("Design").designation("UI Designer")
                .salary(new BigDecimal("75000.00")).joiningDate(LocalDate.of(2025, 2, 1))
                .status(EmployeeStatus.ONBOARDING).build());

        userAccountRepository.save(UserAccount.builder()
                .email("nikhil@company.com")
                .passwordHash(passwordEncoder.encode("EmpPass@123"))
                .role(Role.EMPLOYEE)
                .enabled(true)
                .mustChangePassword(false)
                .employee(activeEmp)
                .build());

        userAccountRepository.save(UserAccount.builder()
                .email("pooja@company.com")
                .passwordHash(passwordEncoder.encode("EmpPass@123"))
                .role(Role.EMPLOYEE)
                .enabled(true)
                .mustChangePassword(false)
                .employee(onboardingEmp)
                .build());

        LeaveType annual = leaveTypeRepository.save(LeaveType.builder()
                .name("Annual Exit Test Leave").yearlyQuota(12).carryForward(false).build());
        leaveBalanceRepository.save(LeaveBalance.builder()
                .employee(activeEmp).leaveType(annual).year(LocalDate.now().getYear())
                .allocated(12).used(0).build());
        pendingLeave = leaveRequestRepository.save(LeaveRequest.builder()
                .employee(activeEmp).leaveType(annual)
                .startDate(LocalDate.now().plusDays(10)).endDate(LocalDate.now().plusDays(11))
                .days(2).reason("Pending leave before resignation").status(LeaveStatus.PENDING).build());
    }

    @AfterEach
    void tearDown() {
        cleanAll();
    }

    private void cleanAll() {
        exitTaskRepository.deleteAll();
        separationRepository.deleteAll();
        leaveRequestRepository.deleteAll();
        leaveBalanceRepository.deleteAll();
        leaveTypeRepository.deleteAll();
        onboardingTaskRepository.deleteAll();
        userAccountRepository.deleteAll();
        employeeRepository.deleteAll();
    }

    @Test
    void fullOffboardingLifecycleWithWithdrawClearanceSessionExpiryAndLeaveCancellation() throws Exception {
        LocalDate futureLastDay = LocalDate.now().plusDays(14);

        // 1. ONBOARDING employee cannot submit resignation -> 409
        mockMvc.perform(post("/api/me/separations")
                        .with(httpBasic("pooja@company.com", "EmpPass@123"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reason": "Leaving early", "requestedLastDay": "%s"}
                                """.formatted(futureLastDay)))
                .andExpect(status().isConflict());

        // 2. ACTIVE employee logs in via form login so SessionRegistry tracks an active session
        MvcResult loginResult = mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("email", "nikhil@company.com")
                        .param("password", "EmpPass@123"))
                .andExpect(status().is3xxRedirection())
                .andReturn();
        MockHttpSession empSession = (MockHttpSession) loginResult.getRequest().getSession(false);
        assertThat(empSession).isNotNull();
        String empSessionId = empSession.getId();

        // 3. Employee submits resignation -> 201 SUBMITTED; duplicate rejected -> 409
        MvcResult firstSubmit = mockMvc.perform(post("/api/me/separations")
                        .session(empSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reason": "Pursuing Master's degree", "requestedLastDay": "%s"}
                                """.formatted(futureLastDay)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andReturn();
        long firstSepId = objectMapper.readTree(firstSubmit.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/me/separations")
                        .session(empSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reason": "Duplicate", "requestedLastDay": "%s"}
                                """.formatted(futureLastDay)))
                .andExpect(status().isConflict());

        // 4. Employee withdraws -> WITHDRAWN; resubmits cleanly -> 201 SUBMITTED
        mockMvc.perform(post("/api/me/separations/" + firstSepId + "/withdraw")
                        .session(empSession)
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("WITHDRAWN"));

        MvcResult secondSubmit = mockMvc.perform(post("/api/me/separations")
                        .session(empSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reason": "Joining another team", "requestedLastDay": "%s"}
                                """.formatted(futureLastDay)))
                .andExpect(status().isCreated())
                .andReturn();
        long sepId = objectMapper.readTree(secondSubmit.getResponse().getContentAsString()).get("id").asLong();

        // 5. HR rejection without comment fails -> 400
        mockMvc.perform(post("/api/hr/separations/" + sepId + "/reject")
                        .with(httpBasic("hr@company.com", "HrPass@123"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"hrComment": ""}
                                """))
                .andExpect(status().isBadRequest());

        // 6. HR accepts resignation -> ACCEPTED, employee = NOTICE_PERIOD, 4 exit tasks generated
        MvcResult acceptRes = mockMvc.perform(post("/api/hr/separations/" + sepId + "/accept")
                        .with(httpBasic("hr@company.com", "HrPass@123"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"approvedLastDay": "%s", "hrComment": "Please finish handover"}
                                """.formatted(futureLastDay)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.separation.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.separation.employeeStatus").value("NOTICE_PERIOD"))
                .andExpect(jsonPath("$.exitTasks.length()").value(4))
                .andReturn();

        JsonNode exitTasks = objectMapper.readTree(acceptRes.getResponse().getContentAsString()).get("exitTasks");

        // 7. Employee completes EMPLOYEE-owned exit tasks (auto-moves separation -> IN_CLEARANCE); HR task blocked (403)
        for (JsonNode taskNode : exitTasks) {
            long taskId = taskNode.get("id").asLong();
            String owner = taskNode.get("owner").asString();
            if ("EMPLOYEE".equals(owner)) {
                mockMvc.perform(post("/api/me/separations/tasks/" + taskId + "/complete")
                                .session(empSession)
                                .with(csrf()))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.status").value("DONE"));
            } else {
                mockMvc.perform(post("/api/me/separations/tasks/" + taskId + "/complete")
                                .session(empSession)
                                .with(csrf()))
                        .andExpect(status().isForbidden());
            }
        }

        // Verify Thymeleaf UI pages render cleanly before closing
        mockMvc.perform(get("/ui/me/separation").session(empSession))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("In Clearance")));

        mockMvc.perform(get("/ui/hr/separations").session(empSession))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/ui/hr/separations/" + sepId)
                        .with(httpBasic("hr@company.com", "HrPass@123")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Nikhil Varma")));

        mockMvc.perform(get("/ui/hr/separations/templates")
                        .with(httpBasic("hr@company.com", "HrPass@123")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Exit Checklist Templates")));

        // 8. HR cannot complete offboarding while HR exit tasks remain PENDING -> 409
        mockMvc.perform(post("/api/hr/separations/" + sepId + "/complete")
                        .with(httpBasic("hr@company.com", "HrPass@123"))
                        .with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("still pending")));

        // 9. HR completes HR-owned exit tasks and finalizes offboarding
        for (JsonNode taskNode : exitTasks) {
            if ("HR".equals(taskNode.get("owner").asString())) {
                long taskId = taskNode.get("id").asLong();
                mockMvc.perform(post("/api/hr/exit-tasks/" + taskId + "/complete")
                                .with(httpBasic("hr@company.com", "HrPass@123"))
                                .with(csrf()))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.status").value("DONE"));
            }
        }

        mockMvc.perform(post("/api/hr/separations/" + sepId + "/complete")
                        .with(httpBasic("hr@company.com", "HrPass@123"))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.separation.status").value("COMPLETED"))
                .andExpect(jsonPath("$.separation.employeeStatus").value("EXITED"))
                .andExpect(jsonPath("$.separation.approvedLastDay").value(futureLastDay.toString()));

        // 10. Verify all side effects:
        // (a) Employee is EXITED with exitDate and retained read-only for HR
        Employee exited = employeeRepository.findById(activeEmp.getEmployeeId()).orElseThrow();
        assertThat(exited.getStatus()).isEqualTo(EmployeeStatus.EXITED);
        assertThat(exited.getExitDate()).isEqualTo(futureLastDay);

        mockMvc.perform(get("/api/hr/employees/" + activeEmp.getEmployeeId())
                        .with(httpBasic("hr@company.com", "HrPass@123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EXITED"));

        // (b) Login account disabled
        UserAccount disabledAccount = userAccountRepository.findByEmailIgnoreCase("nikhil@company.com").orElseThrow();
        assertThat(disabledAccount.isEnabled()).isFalse();

        // (c) Active session expired via SessionRegistry & cannot log in again
        SessionInformation sessionInfo = sessionRegistry.getSessionInformation(empSessionId);
        assertThat(sessionInfo).isNotNull();
        assertThat(sessionInfo.isExpired()).isTrue();

        mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("email", "nikhil@company.com")
                        .param("password", "EmpPass@123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?error"));

        // (d) Pending leave request automatically CANCELLED
        LeaveRequest updatedLeave = leaveRequestRepository.findById(pendingLeave.getId()).orElseThrow();
        assertThat(updatedLeave.getStatus()).isEqualTo(LeaveStatus.CANCELLED);
    }
}
