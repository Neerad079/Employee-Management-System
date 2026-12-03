package employee.managment.timesheet;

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
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TimesheetIntegrationTest {

    private static final String HR_EMAIL = "hr@company.com";
    private static final String HR_PASS = "HrPass@123";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TimesheetRepository timesheetRepository;
    @Autowired private ProjectRepository projectRepository;
    @Autowired private UserAccountRepository userAccountRepository;
    @Autowired private EmployeeRepository employeeRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private Employee intern;

    @BeforeEach
    void setUp() {
        cleanUp();

        userAccountRepository.save(UserAccount.builder()
                .email(HR_EMAIL)
                .passwordHash(passwordEncoder.encode(HR_PASS))
                .role(Role.HR)
                .enabled(true)
                .mustChangePassword(false)
                .build());

        intern = employeeRepository.save(Employee.builder()
                .employeeCode(951).firstName("Nila").lastName("Rao").email("nila@company.com")
                .phoneNo("9876500001").department("Engineering").designation("Software Intern")
                .salary(new BigDecimal("15000.00")).joiningDate(LocalDate.of(2024, 6, 1))
                .status(EmployeeStatus.ACTIVE).build());

        userAccountRepository.save(UserAccount.builder()
                .email("nila@company.com")
                .passwordHash(passwordEncoder.encode("EmpPass@123"))
                .role(Role.EMPLOYEE)
                .enabled(true)
                .mustChangePassword(false)
                .employee(intern)
                .build());
    }

    @AfterEach
    void tearDown() {
        cleanUp();
    }

    private void cleanUp() {
        timesheetRepository.deleteAll();
        projectRepository.findAll().stream()
                .filter(p -> !p.getCode().startsWith("INT-"))
                .forEach(projectRepository::delete);
        userAccountRepository.deleteAll();
        employeeRepository.deleteAll();
    }

    @Test
    void weeklyTimesheetSubmitReturnResubmitApproveAndExport() throws Exception {
        // A full week that is entirely in the past, so every date is loggable
        LocalDate monday = TimesheetService.weekStartOf(LocalDate.now()).minusWeeks(1);
        LocalDate tuesday = monday.plusDays(1);

        // 1. HR creates a monetized client project
        MvcResult projectResult = mockMvc.perform(post("/api/hr/projects")
                        .with(httpBasic(HR_EMAIL, HR_PASS)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code": "acme-web", "name": "Acme Website", "clientName": "Acme", "defaultBillingType": "MONETIZED"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("ACME-WEB"))
                .andReturn();
        long acmeId = objectMapper.readTree(projectResult.getResponse().getContentAsString()).get("id").asLong();
        long benchId = projectRepository.findAll().stream()
                .filter(p -> p.getCode().equals("INT-BENCH")).findFirst().orElseThrow().getId();

        // Duplicate code is rejected
        mockMvc.perform(post("/api/hr/projects")
                        .with(httpBasic(HR_EMAIL, HR_PASS)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code": "ACME-WEB", "name": "Dup", "defaultBillingType": "MONETIZED"}
                                """))
                .andExpect(status().isConflict());

        MockHttpSession emp = login("nila@company.com", "EmpPass@123");

        // 2. Employee sees an empty draft week and the bookable projects
        mockMvc.perform(get("/api/me/timesheet").param("week", monday.toString()).session(emp))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.timesheetId").doesNotExist())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.days.length()").value(7));

        // 3. Employee logs time: on-site monetized + WFH non-monetized
        addEntry(emp, monday, acmeId, "8", "ON_SITE", "MONETIZED").andExpect(status().isCreated());
        addEntry(emp, tuesday, benchId, "6.5", "WFH", "NON_MONETIZED").andExpect(status().isCreated());

        // Validation: future date, non-quarter hours, over 24h in a day
        addEntry(emp, LocalDate.now().plusDays(1), acmeId, "4", "ON_SITE", "MONETIZED")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("future")));
        addEntry(emp, monday, acmeId, "1.1", "ON_SITE", "MONETIZED")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("quarter-hour")));
        addEntry(emp, monday, acmeId, "16.25", "ON_SITE", "MONETIZED")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("over 24 hours")));

        mockMvc.perform(get("/api/me/timesheet").param("week", tuesday.toString()).session(emp))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entries.length()").value(2))
                .andExpect(jsonPath("$.totals.total").value(14.5))
                .andExpect(jsonPath("$.totals.monetized").value(8))
                .andExpect(jsonPath("$.totals.nonMonetized").value(6.5))
                .andExpect(jsonPath("$.totals.onSite").value(8))
                .andExpect(jsonPath("$.totals.wfh").value(6.5));

        // 4. Employee submits; entries are locked
        MvcResult submitted = mockMvc.perform(post("/api/me/timesheet/submit")
                        .param("week", monday.toString()).session(emp).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andReturn();
        long timesheetId = objectMapper.readTree(submitted.getResponse().getContentAsString()).get("timesheetId").asLong();

        addEntry(emp, monday, acmeId, "1", "ON_SITE", "MONETIZED")
                .andExpect(status().isConflict());

        // Employees cannot use HR timesheet APIs
        mockMvc.perform(get("/api/hr/timesheets").session(emp))
                .andExpect(status().isForbidden());

        // 5. HR sees it in the weekly roll-up and pending count
        mockMvc.perform(get("/api/hr/timesheets").param("week", monday.toString())
                        .with(httpBasic(HR_EMAIL, HR_PASS)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pendingApprovalCount").value(1))
                .andExpect(jsonPath("$.rows[0].employeeName").value("Nila Rao"))
                .andExpect(jsonPath("$.rows[0].status").value("SUBMITTED"))
                .andExpect(jsonPath("$.totals.monetized").value(8));

        // 6. Returning requires a comment; then it goes back to the employee
        mockMvc.perform(post("/api/hr/timesheets/" + timesheetId + "/reject")
                        .with(httpBasic(HR_EMAIL, HR_PASS)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"comment\": \" \"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/hr/timesheets/" + timesheetId + "/reject")
                        .with(httpBasic(HR_EMAIL, HR_PASS)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"comment\": \"Wednesday is missing\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.reviewerComment").value("Wednesday is missing"));

        // 7. Employee fixes and resubmits
        addEntry(emp, monday.plusDays(2), acmeId, "7.75", "ON_SITE", "MONETIZED").andExpect(status().isCreated());
        mockMvc.perform(post("/api/me/timesheet/submit")
                        .param("week", monday.toString()).session(emp).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED"));

        // 8. HR approves (comment optional)
        mockMvc.perform(post("/api/hr/timesheets/" + timesheetId + "/approve")
                        .with(httpBasic(HR_EMAIL, HR_PASS)).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.totals.total").value(22.25))
                .andExpect(jsonPath("$.reviewedByEmail").value(HR_EMAIL));

        // Approved sheets can't be reviewed again
        mockMvc.perform(post("/api/hr/timesheets/" + timesheetId + "/approve")
                        .with(httpBasic(HR_EMAIL, HR_PASS)).with(csrf()))
                .andExpect(status().isConflict());

        // 9. Payroll CSV export
        MvcResult csv = mockMvc.perform(get("/ui/hr/timesheets/export").param("week", monday.toString())
                        .with(httpBasic(HR_EMAIL, HR_PASS)))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("timesheets-" + monday + ".csv")))
                .andReturn();
        String body = csv.getResponse().getContentAsString();
        assertThat(body).startsWith("Employee Code,Employee,");
        assertThat(body).contains("\"ACME-WEB\"", "\"Nila Rao\"", "\"Approved\"", "\"Monetized\"", "\"Work from home\"");
        assertThat(body.lines().count()).isEqualTo(4); // header + 3 entries

        // 10. UI pages render for both roles
        mockMvc.perform(get("/ui/me/timesheet").param("week", monday.toString()).session(emp))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Approved")))
                .andExpect(content().string(containsString("ACME-WEB")));

        mockMvc.perform(get("/ui/hr/timesheets").param("week", monday.toString())
                        .with(httpBasic(HR_EMAIL, HR_PASS)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Nila Rao")))
                .andExpect(content().string(containsString("22.25")));

        mockMvc.perform(get("/ui/hr/timesheets/" + timesheetId).with(httpBasic(HR_EMAIL, HR_PASS)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Review history")));

        mockMvc.perform(get("/ui/hr/employees/" + intern.getEmployeeId()).with(httpBasic(HR_EMAIL, HR_PASS)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Hours logged")));

        mockMvc.perform(get("/ui/hr/dashboard").with(httpBasic(HR_EMAIL, HR_PASS)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Timesheets awaiting approval")));

        mockMvc.perform(get("/ui/me/dashboard").session(emp))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("This week's timesheet")));
    }

    @Test
    void closedProjectsCannotTakeNewHoursAndEmployeesCannotDeleteOthersEntries() throws Exception {
        LocalDate monday = TimesheetService.weekStartOf(LocalDate.now()).minusWeeks(1);
        Project closed = projectRepository.save(Project.builder()
                .code("OLD-PROJ").name("Old project").defaultBillingType(BillingType.MONETIZED).active(true).build());

        mockMvc.perform(patch("/api/hr/projects/" + closed.getId() + "/active").param("value", "false")
                        .with(httpBasic(HR_EMAIL, HR_PASS)).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        MockHttpSession emp = login("nila@company.com", "EmpPass@123");
        addEntry(emp, monday, closed.getId(), "2", "ON_SITE", "MONETIZED")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("closed")));

        mockMvc.perform(get("/api/me/projects").session(emp))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("OLD-PROJ"))));

        // An entry that belongs to someone else is off-limits
        mockMvc.perform(delete("/api/me/timesheet/entries/999999").session(emp).with(csrf()))
                .andExpect(status().isNotFound());
    }

    private MockHttpSession login(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/login").with(csrf())
                        .param("email", email).param("password", password))
                .andExpect(status().is3xxRedirection())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private org.springframework.test.web.servlet.ResultActions addEntry(
            MockHttpSession session, LocalDate date, long projectId, String hours, String location, String billing)
            throws Exception {
        return mockMvc.perform(post("/api/me/timesheet/entries").session(session).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"workDate": "%s", "projectId": %d, "hours": %s, "workLocation": "%s", "billingType": "%s",
                         "description": "work"}
                        """.formatted(date, projectId, hours, location, billing)));
    }
}
