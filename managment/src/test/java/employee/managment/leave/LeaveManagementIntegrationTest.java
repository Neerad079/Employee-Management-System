package employee.managment.leave;

import employee.managment.auth.Role;
import employee.managment.auth.UserAccount;
import employee.managment.auth.UserAccountRepository;
import employee.managment.employee.Employee;
import employee.managment.employee.EmployeeRepository;
import employee.managment.employee.EmployeeStatus;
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
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class LeaveManagementIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private LeaveRequestRepository leaveRequestRepository;
    @Autowired private LeaveBalanceRepository leaveBalanceRepository;
    @Autowired private LeaveTypeRepository leaveTypeRepository;
    @Autowired private HolidayRepository holidayRepository;
    @Autowired private UserAccountRepository userAccountRepository;
    @Autowired private EmployeeRepository employeeRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private Employee activeEmp;
    private Employee onboardingEmp;

    @BeforeEach
    void setUp() {
        leaveRequestRepository.deleteAll();
        leaveBalanceRepository.deleteAll();
        leaveTypeRepository.deleteAll();
        holidayRepository.deleteAll();
        userAccountRepository.deleteAll();
        employeeRepository.deleteAll();

        userAccountRepository.save(UserAccount.builder()
                .email("hr@company.com")
                .passwordHash(passwordEncoder.encode("HrPass@123"))
                .role(Role.HR)
                .enabled(true)
                .mustChangePassword(false)
                .build());

        activeEmp = employeeRepository.save(Employee.builder()
                .employeeCode(901).firstName("Rohan").lastName("Verma").email("rohan@company.com")
                .phoneNo("9876543210").department("Engineering").designation("Backend Engineer")
                .salary(new BigDecimal("90000.00")).joiningDate(LocalDate.of(2024, 1, 10))
                .status(EmployeeStatus.ACTIVE).build());

        onboardingEmp = employeeRepository.save(Employee.builder()
                .employeeCode(902).firstName("Tara").lastName("Sen").email("tara@company.com")
                .phoneNo("9876543211").department("Design").designation("Designer")
                .salary(new BigDecimal("70000.00")).joiningDate(LocalDate.of(2025, 1, 10))
                .status(EmployeeStatus.ONBOARDING).build());

        userAccountRepository.save(UserAccount.builder()
                .email("rohan@company.com")
                .passwordHash(passwordEncoder.encode("EmpPass@123"))
                .role(Role.EMPLOYEE)
                .enabled(true)
                .mustChangePassword(false)
                .employee(activeEmp)
                .build());
    }

    @AfterEach
    void tearDown() {
        leaveRequestRepository.deleteAll();
        leaveBalanceRepository.deleteAll();
        leaveTypeRepository.deleteAll();
        holidayRepository.deleteAll();
        userAccountRepository.deleteAll();
        employeeRepository.deleteAll();
    }

    @Test
    void endToEndLeaveWorkflowWithHolidaysBulkGrantOverlapBalanceAndApproval() throws Exception {
        // Pick a future Monday with at least 4 weeks left in the same calendar year
        LocalDate candidateMonday = LocalDate.now().plusWeeks(2).with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY));
        if (candidateMonday.plusWeeks(4).getYear() != candidateMonday.getYear()) {
            candidateMonday = LocalDate.of(candidateMonday.getYear() + 1, 1, 1)
                    .with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY));
        }
        LocalDate midweekHoliday = candidateMonday.plusDays(2); // Wednesday
        LocalDate friday = candidateMonday.plusDays(4);
        int year = candidateMonday.getYear();

        // 1. HR adds a Wednesday holiday
        mockMvc.perform(post("/api/hr/holidays")
                        .with(httpBasic("hr@company.com", "HrPass@123"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"holidayDate": "%s", "name": "Company Foundation Day"}
                                """.formatted(midweekHoliday)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Company Foundation Day"));

        // 2. HR creates Annual Leave type
        MvcResult typeResult = mockMvc.perform(post("/api/hr/leave-types")
                        .with(httpBasic("hr@company.com", "HrPass@123"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Annual Leave", "yearlyQuota": 12, "carryForward": true}
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        long leaveTypeId = objectMapper.readTree(typeResult.getResponse().getContentAsString()).get("id").asLong();

        // 3. HR bulk-grants 5 days to ACTIVE employees only (Rohan gets 5; Onboarding Tara does not)
        mockMvc.perform(post("/api/hr/leave-balances/bulk-grant")
                        .with(httpBasic("hr@company.com", "HrPass@123"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"leaveTypeId": %d, "year": %d, "days": 5}
                                """.formatted(leaveTypeId, year)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].employeeId").value(activeEmp.getEmployeeId()))
                .andExpect(jsonPath("$[0].allocated").value(5));

        // 4. Rohan logs in and applies for Mon-Fri (5 weekdays minus 1 Wednesday holiday = 4 working days)
        MvcResult loginResult = mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("email", "rohan@company.com")
                        .param("password", "EmpPass@123"))
                .andExpect(status().is3xxRedirection())
                .andReturn();
        MockHttpSession empSession = (MockHttpSession) loginResult.getRequest().getSession(false);
        assertThat(empSession).isNotNull();

        MvcResult applyResult = mockMvc.perform(post("/api/me/leaves")
                        .session(empSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "leaveTypeId": %d,
                                  "startDate": "%s",
                                  "endDate": "%s",
                                  "reason": "Family vacation"
                                }
                                """.formatted(leaveTypeId, candidateMonday, friday)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.days").value(4))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn();

        long requestId = objectMapper.readTree(applyResult.getResponse().getContentAsString()).get("id").asLong();

        // 5. Overlapping request rejected with 409 Conflict
        mockMvc.perform(post("/api/me/leaves")
                        .session(empSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "leaveTypeId": %d,
                                  "startDate": "%s",
                                  "endDate": "%s",
                                  "reason": "Overlap test"
                                }
                                """.formatted(leaveTypeId, candidateMonday.plusDays(1), candidateMonday.plusDays(3))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        // 6. Request exceeding balance (2 full weeks = 10 days > 5 remaining) -> 422
        LocalDate laterMonday = candidateMonday.plusWeeks(1);
        mockMvc.perform(post("/api/me/leaves")
                        .session(empSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "leaveTypeId": %d,
                                  "startDate": "%s",
                                  "endDate": "%s",
                                  "reason": "Too long"
                                }
                                """.formatted(leaveTypeId, laterMonday, laterMonday.plusDays(11))))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.status").value(422));

        // 7. HR rejection without comment fails with 400
        mockMvc.perform(post("/api/hr/leave-requests/" + requestId + "/reject")
                        .with(httpBasic("hr@company.com", "HrPass@123"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"comment": ""}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        // 8. HR approves request -> status APPROVED & balance atomically deducted (5 -> used 4, remaining 1)
        mockMvc.perform(post("/api/hr/leave-requests/" + requestId + "/approve")
                        .with(httpBasic("hr@company.com", "HrPass@123"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"comment": "Have a nice vacation"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.reviewerComment").value("Have a nice vacation"));

        mockMvc.perform(get("/api/me/leave-balances?year=" + year).session(empSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].allocated").value(5))
                .andExpect(jsonPath("$[0].used").value(4))
                .andExpect(jsonPath("$[0].remaining").value(1));

        // 9. Employee cannot cancel an already-APPROVED request (409)
        mockMvc.perform(post("/api/me/leaves/" + requestId + "/cancel")
                        .session(empSession)
                        .with(csrf()))
                .andExpect(status().isConflict());

        // 10. Employee applies for 1 remaining day and cancels it while PENDING
        MvcResult secondApply = mockMvc.perform(post("/api/me/leaves")
                        .session(empSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "leaveTypeId": %d,
                                  "startDate": "%s",
                                  "endDate": "%s",
                                  "reason": "Personal errand"
                                }
                                """.formatted(leaveTypeId, laterMonday, laterMonday)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.days").value(1))
                .andReturn();

        JsonNode secondJson = objectMapper.readTree(secondApply.getResponse().getContentAsString());
        long secondId = secondJson.get("id").asLong();

        mockMvc.perform(post("/api/me/leaves/" + secondId + "/cancel")
                        .session(empSession)
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        // 11. UI pages render cleanly and respect role separation
        mockMvc.perform(get("/ui/me/leaves?year=" + year).session(empSession))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Annual Leave")))
                .andExpect(content().string(containsString("Company Foundation Day")));

        mockMvc.perform(get("/ui/hr/leaves").session(empSession))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/ui/hr/holidays?year=" + year)
                        .with(httpBasic("hr@company.com", "HrPass@123")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Company Foundation Day")));

        mockMvc.perform(get("/ui/hr/leave-types?year=" + year)
                        .with(httpBasic("hr@company.com", "HrPass@123")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Annual Leave")));

        mockMvc.perform(get("/ui/hr/leaves?status=ALL")
                        .with(httpBasic("hr@company.com", "HrPass@123")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Rohan Verma")));
    }
}
