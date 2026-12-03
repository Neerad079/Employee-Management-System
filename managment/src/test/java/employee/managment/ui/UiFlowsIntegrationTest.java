package employee.managment.ui;

import employee.managment.auth.Role;
import employee.managment.auth.UserAccount;
import employee.managment.auth.UserAccountRepository;
import employee.managment.employee.Employee;
import employee.managment.employee.EmployeeRepository;
import employee.managment.employee.EmployeeStatus;
import employee.managment.leave.HolidayRepository;
import employee.managment.leave.LeaveBalanceRepository;
import employee.managment.leave.LeaveRequestRepository;
import employee.managment.leave.LeaveType;
import employee.managment.leave.LeaveTypeRepository;
import employee.managment.onboarding.OnboardingTaskRepository;
import employee.managment.onboarding.OnboardingTaskTemplateRepository;
import employee.managment.separation.ExitTaskRepository;
import employee.managment.separation.ExitTaskTemplateRepository;
import employee.managment.separation.SeparationRequestRepository;
import employee.managment.timesheet.Project;
import employee.managment.timesheet.ProjectRepository;
import employee.managment.timesheet.TimesheetEntryRepository;
import employee.managment.timesheet.TimesheetRepository;
import employee.managment.timesheet.TimesheetService;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Drives the real Thymeleaf form paths (not the JSON API) for every feature, focusing on
 * validation and edge cases: what a user sees when they submit bad data, edit URLs by hand,
 * or reach for something their role doesn't allow.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class UiFlowsIntegrationTest {

    private static final String HR = "hr@company.com";
    private static final String HR_PASS = "HrPass@123";
    private static final String EMP = "mira@company.com";
    private static final String EMP_PASS = "EmpPass@123";

    @Autowired private MockMvc mockMvc;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private UserAccountRepository userAccountRepository;
    @Autowired private EmployeeRepository employeeRepository;
    @Autowired private TimesheetRepository timesheetRepository;
    @Autowired private TimesheetEntryRepository timesheetEntryRepository;
    @Autowired private ProjectRepository projectRepository;
    @Autowired private LeaveRequestRepository leaveRequestRepository;
    @Autowired private LeaveBalanceRepository leaveBalanceRepository;
    @Autowired private LeaveTypeRepository leaveTypeRepository;
    @Autowired private HolidayRepository holidayRepository;
    @Autowired private OnboardingTaskRepository onboardingTaskRepository;
    @Autowired private OnboardingTaskTemplateRepository onboardingTemplateRepository;
    @Autowired private ExitTaskRepository exitTaskRepository;
    @Autowired private ExitTaskTemplateRepository exitTemplateRepository;
    @Autowired private SeparationRequestRepository separationRepository;

    private Employee mira;
    private long onboardingTemplatesBefore;
    private long exitTemplatesBefore;

    @BeforeEach
    void setUp() {
        cleanUp();
        onboardingTemplatesBefore = onboardingTemplateRepository.count();
        exitTemplatesBefore = exitTemplateRepository.count();

        userAccountRepository.save(UserAccount.builder()
                .email(HR).passwordHash(passwordEncoder.encode(HR_PASS))
                .role(Role.HR).enabled(true).mustChangePassword(false).build());

        mira = employeeRepository.save(Employee.builder()
                .employeeCode(961).firstName("Mira").lastName("Nair").email(EMP)
                .phoneNo("9876500061").department("Engineering").designation("Software Intern")
                .salary(new BigDecimal("15000.00")).joiningDate(LocalDate.of(2024, 6, 3))
                .status(EmployeeStatus.ACTIVE).build());

        userAccountRepository.save(UserAccount.builder()
                .email(EMP).passwordHash(passwordEncoder.encode(EMP_PASS))
                .role(Role.EMPLOYEE).enabled(true).mustChangePassword(false).employee(mira).build());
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
        exitTaskRepository.deleteAll();
        separationRepository.deleteAll();
        leaveRequestRepository.deleteAll();
        leaveBalanceRepository.deleteAll();
        leaveTypeRepository.deleteAll();
        holidayRepository.deleteAll();
        onboardingTaskRepository.deleteAll();
        onboardingTemplateRepository.findAll().stream()
                .filter(t -> t.getTitle().startsWith("QA "))
                .forEach(onboardingTemplateRepository::delete);
        exitTemplateRepository.findAll().stream()
                .filter(t -> t.getTitle().startsWith("QA "))
                .forEach(exitTemplateRepository::delete);
        userAccountRepository.deleteAll();
        employeeRepository.deleteAll();
    }

    // ------------------------------------------------------------------
    // Sign-in and passwords
    // ------------------------------------------------------------------

    @Test
    void signInPageOffersPasswordRevealAndRejectsBadCredentials() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-reveal=\"hr-password\"")))
                .andExpect(content().string(containsString("data-reveal=\"emp-password\"")))
                .andExpect(content().string(containsString("Caps Lock is on")));

        mockMvc.perform(post("/login").with(csrf()).param("email", EMP).param("password", "wrong-password"))
                .andExpect(redirectedUrl("/login?error"));

        mockMvc.perform(post("/login").with(csrf()).param("email", "nobody@company.com").param("password", EMP_PASS))
                .andExpect(redirectedUrl("/login?error"));

        // Sign-in without a CSRF token is refused
        mockMvc.perform(post("/login").param("email", EMP).param("password", EMP_PASS))
                .andExpect(status().isForbidden());

        MockHttpSession emp = login(EMP, EMP_PASS);
        mockMvc.perform(post("/logout").session(emp).with(csrf()).accept(MediaType.TEXT_HTML))
                .andExpect(redirectedUrl("/login?logout"));
        mockMvc.perform(get("/ui/me/dashboard").session(emp))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    void changePasswordFormShowsErrorsForShortMismatchedAndWrongCurrent() throws Exception {
        MockHttpSession emp = login(EMP, EMP_PASS);

        mockMvc.perform(get("/change-password").session(emp))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-reveal=\"newPassword\"")));

        mockMvc.perform(post("/change-password").session(emp).with(csrf())
                        .param("currentPassword", EMP_PASS).param("newPassword", "short").param("confirmPassword", "short"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("passwordForm", "newPassword"));

        mockMvc.perform(post("/change-password").session(emp).with(csrf())
                        .param("currentPassword", EMP_PASS).param("newPassword", "NewPass@2026").param("confirmPassword", "Other@2026"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("passwordForm", "confirmPassword"));

        mockMvc.perform(post("/change-password").session(emp).with(csrf())
                        .param("currentPassword", "not-my-password").param("newPassword", "NewPass@2026").param("confirmPassword", "NewPass@2026"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("passwordForm", "currentPassword"));

        mockMvc.perform(post("/change-password").session(emp).with(csrf())
                        .param("currentPassword", EMP_PASS).param("newPassword", "NewPass@2026").param("confirmPassword", "NewPass@2026"))
                .andExpect(redirectedUrl("/dashboard"));

        mockMvc.perform(post("/login").with(csrf()).param("email", EMP).param("password", "NewPass@2026"))
                .andExpect(redirectedUrl("/dashboard"));
    }

    // ------------------------------------------------------------------
    // Employees + directory
    // ------------------------------------------------------------------

    @Test
    void employeeFormValidatesEveryFieldAndDirectoryFiltersByStatus() throws Exception {
        // Everything blank
        mockMvc.perform(hr(post("/ui/hr/employees")))
                .andExpect(status().isOk())
                .andExpect(view().name("employees/form"))
                .andExpect(model().attributeHasFieldErrors("employee",
                        "employeeCode", "firstName", "email", "phoneNo", "department", "designation", "salary", "joiningDate"));

        // Bad phone, future joining date, malformed email
        mockMvc.perform(employeeForm(hr(post("/ui/hr/employees")), 962, "not-an-email", "12345", LocalDate.now().plusDays(3)))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("employee", "email", "phoneNo", "joiningDate"));

        // Duplicate email and duplicate code
        mockMvc.perform(employeeForm(hr(post("/ui/hr/employees")), 963, EMP, "9876500063", LocalDate.now()))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("employee", "email"));
        mockMvc.perform(employeeForm(hr(post("/ui/hr/employees")), 961, "fresh@company.com", "9876500064", LocalDate.now()))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("employee", "employeeCode"));

        // Valid create provisions a sign-in and shows the one-time password
        MvcResult created = mockMvc.perform(employeeForm(hr(post("/ui/hr/employees")), 964, "kabir@company.com", "9876500065", LocalDate.now()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("temporaryPassword"))
                .andReturn();
        String profileUrl = created.getResponse().getRedirectedUrl();
        assertThat(profileUrl).startsWith("/ui/hr/employees/");

        // Directory: name + status only, filter chips work with and without search
        mockMvc.perform(hr(get("/ui/hr/employees")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Mira Nair")))
                .andExpect(content().string(containsString("Kabir Das")))
                .andExpect(content().string(not(containsString("15,000.00"))));
        mockMvc.perform(hr(get("/ui/hr/employees").param("status", "ONBOARDING")))
                .andExpect(content().string(containsString("Kabir Das")))
                .andExpect(content().string(not(containsString("Mira Nair"))));
        mockMvc.perform(hr(get("/ui/hr/employees").param("status", "ACTIVE").param("keyword", "kabir")))
                .andExpect(content().string(containsString("Nobody matches")));
        mockMvc.perform(hr(get("/ui/hr/employees").param("status", "NOT_A_STATUS")))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("That link isn&#39;t valid")));

        // Illegal lifecycle move (Onboarding -> Exited) is refused, not applied
        long kabirId = Long.parseLong(profileUrl.substring(profileUrl.lastIndexOf('/') + 1));
        mockMvc.perform(hr(post("/ui/hr/employees/" + kabirId + "/status").param("status", "NOTICE_PERIOD")))
                .andExpect(flash().attributeExists("errorMessage"));
        assertThat(employeeRepository.findById(kabirId).orElseThrow().getStatus()).isEqualTo(EmployeeStatus.ONBOARDING);
        mockMvc.perform(hr(post("/ui/hr/employees/" + kabirId + "/status").param("status", "BOGUS")))
                .andExpect(status().isBadRequest());

        // Deactivate, then the record is read-only
        mockMvc.perform(hr(post("/ui/hr/employees/" + kabirId + "/deactivate")))
                .andExpect(status().is3xxRedirection());
        assertThat(employeeRepository.findById(kabirId).orElseThrow().getStatus()).isEqualTo(EmployeeStatus.EXITED);
        mockMvc.perform(hr(get("/ui/hr/employees/" + kabirId + "/edit")))
                .andExpect(redirectedUrl("/ui/hr/employees/" + kabirId))
                .andExpect(flash().attributeExists("errorMessage"));

        // Unknown employee -> styled 404 page
        mockMvc.perform(hr(get("/ui/hr/employees/999999")))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("Go to my dashboard")));
    }

    // ------------------------------------------------------------------
    // Leave
    // ------------------------------------------------------------------

    @Test
    void leaveSetupAndRequestsRejectBadInputThroughTheUi() throws Exception {
        int year = LocalDate.now().getYear();

        // Leave type: blank is rejected, valid is created
        mockMvc.perform(hr(post("/ui/hr/leave-types")).param("name", "").param("yearlyQuota", ""))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("leaveTypeForm", "name", "yearlyQuota"));
        mockMvc.perform(hr(post("/ui/hr/leave-types")).param("name", "QA Annual").param("yearlyQuota", "12"))
                .andExpect(status().is3xxRedirection());
        LeaveType annual = leaveTypeRepository.findAll().stream().filter(t -> t.getName().equals("QA Annual")).findFirst().orElseThrow();

        // Duplicate leave type name does not create a second row
        mockMvc.perform(hr(post("/ui/hr/leave-types")).param("name", "QA Annual").param("yearlyQuota", "5"));
        assertThat(leaveTypeRepository.findAll().stream().filter(t -> t.getName().equals("QA Annual")).count()).isEqualTo(1);

        // Holiday: duplicate date is refused
        LocalDate holiday = LocalDate.now().plusDays(40);
        mockMvc.perform(hr(post("/ui/hr/holidays")).param("holidayDate", holiday.toString()).param("name", "QA Day"))
                .andExpect(status().is3xxRedirection());
        mockMvc.perform(hr(post("/ui/hr/holidays")).param("holidayDate", holiday.toString()).param("name", "QA Day Again"));
        assertThat(holidayRepository.count()).isEqualTo(1);

        // Balance allocation: negative days are refused and nothing is stored
        mockMvc.perform(hr(post("/ui/hr/leave-balances/allocate"))
                        .param("employeeId", mira.getEmployeeId().toString())
                        .param("leaveTypeId", annual.getId().toString())
                        .param("year", String.valueOf(year)).param("allocated", "-2"))
                .andExpect(flash().attribute("errorMessage", containsString("Allocated days cannot be negative")));
        assertThat(leaveBalanceRepository.count()).isZero();
        mockMvc.perform(hr(post("/ui/hr/leave-balances/allocate"))
                        .param("employeeId", mira.getEmployeeId().toString())
                        .param("leaveTypeId", annual.getId().toString())
                        .param("year", String.valueOf(year)).param("allocated", "3"))
                .andExpect(status().is3xxRedirection());

        MockHttpSession emp = login(EMP, EMP_PASS);

        // Past start date and reversed dates are rejected with a visible message
        mockMvc.perform(post("/ui/me/leaves").session(emp).with(csrf())
                        .param("leaveTypeId", annual.getId().toString())
                        .param("startDate", LocalDate.now().minusDays(5).toString())
                        .param("endDate", LocalDate.now().minusDays(4).toString())
                        .param("reason", "Trip"))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("errorMessage"));

        LocalDate monday = nextMondayInSameYear();
        mockMvc.perform(post("/ui/me/leaves").session(emp).with(csrf())
                        .param("leaveTypeId", annual.getId().toString())
                        .param("startDate", monday.plusDays(2).toString())
                        .param("endDate", monday.toString())
                        .param("reason", "Trip"))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("errorMessage"));

        // More days than the balance
        mockMvc.perform(post("/ui/me/leaves").session(emp).with(csrf())
                        .param("leaveTypeId", annual.getId().toString())
                        .param("startDate", monday.toString())
                        .param("endDate", monday.plusDays(4).toString())
                        .param("reason", "Long trip"))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("errorMessage"));

        // A valid request, then HR must give a reason to reject
        mockMvc.perform(post("/ui/me/leaves").session(emp).with(csrf())
                        .param("leaveTypeId", annual.getId().toString())
                        .param("startDate", monday.toString())
                        .param("endDate", monday.plusDays(1).toString())
                        .param("reason", "Family event"))
                .andExpect(status().is3xxRedirection());
        long requestId = leaveRequestRepository.findAll().get(0).getId();

        mockMvc.perform(hr(post("/ui/hr/leaves/" + requestId + "/reject")).param("comment", "  "))
                .andExpect(flash().attributeExists("errorMessage"));
        mockMvc.perform(hr(post("/ui/hr/leaves/" + requestId + "/approve")))
                .andExpect(flash().attributeExists("successMessage"));

        // Approved leave can't be cancelled by the employee
        mockMvc.perform(post("/ui/me/leaves/" + requestId + "/cancel").session(emp).with(csrf()))
                .andExpect(flash().attributeExists("errorMessage"));
    }

    // ------------------------------------------------------------------
    // Onboarding / exit checklist templates + separation
    // ------------------------------------------------------------------

    @Test
    void checklistTemplatesAndResignationValidateInput() throws Exception {
        mockMvc.perform(hr(post("/ui/hr/onboarding/templates")).param("title", "").param("owner", "EMPLOYEE").param("dueAfterDays", "1"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("templateForm", "title"));
        mockMvc.perform(hr(post("/ui/hr/onboarding/templates")).param("title", "QA Laptop setup").param("owner", "EMPLOYEE").param("dueAfterDays", "2"))
                .andExpect(status().is3xxRedirection());
        assertThat(onboardingTemplateRepository.count()).isEqualTo(onboardingTemplatesBefore + 1);

        mockMvc.perform(hr(post("/ui/hr/separations/templates")).param("title", "").param("owner", "HR").param("dueAfterDays", "3"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("templateForm", "title"));
        mockMvc.perform(hr(post("/ui/hr/separations/templates")).param("title", "QA Return badge").param("owner", "HR").param("dueAfterDays", "3"))
                .andExpect(status().is3xxRedirection());
        assertThat(exitTemplateRepository.count()).isEqualTo(exitTemplatesBefore + 1);

        MockHttpSession emp = login(EMP, EMP_PASS);

        // Last day in the past is rejected
        mockMvc.perform(post("/ui/me/separation").session(emp).with(csrf())
                        .param("reason", "Higher studies").param("requestedLastDay", LocalDate.now().minusDays(1).toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("alert-error")));

        mockMvc.perform(post("/ui/me/separation").session(emp).with(csrf())
                        .param("reason", "Higher studies").param("requestedLastDay", LocalDate.now().plusDays(30).toString()))
                .andExpect(status().is3xxRedirection());

        // A second open resignation is refused
        mockMvc.perform(post("/ui/me/separation").session(emp).with(csrf())
                        .param("reason", "Again").param("requestedLastDay", LocalDate.now().plusDays(31).toString()));
        assertThat(separationRepository.count()).isEqualTo(1);

        long sepId = separationRepository.findAll().get(0).getId();

        // Accept without the approved last day: styled 400, not a stack trace
        mockMvc.perform(hr(post("/ui/hr/separations/" + sepId + "/accept")))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("Something is missing")));

        // Reject needs a comment
        mockMvc.perform(hr(post("/ui/hr/separations/" + sepId + "/reject")).param("hrComment", ""))
                .andExpect(flash().attributeExists("errorMessage"));

        // Employees can't reach HR pages
        mockMvc.perform(get("/ui/hr/separations").session(emp)).andExpect(status().isForbidden());
    }

    // ------------------------------------------------------------------
    // Timesheet + projects edge cases (UI paths)
    // ------------------------------------------------------------------

    @Test
    void timesheetUiHandlesEmptyLockedMalformedAndHostileInput() throws Exception {
        LocalDate monday = TimesheetService.weekStartOf(LocalDate.now()).minusWeeks(1);
        long bench = projectRepository.findAll().stream().filter(p -> p.getCode().equals("INT-BENCH")).findFirst().orElseThrow().getId();
        MockHttpSession emp = login(EMP, EMP_PASS);

        // Submitting an empty week explains why
        mockMvc.perform(post("/ui/me/timesheet/submit").session(emp).with(csrf()).param("week", monday.toString()))
                .andExpect(flash().attribute("errorMessage", containsString("Log some hours")));

        // Malformed week in the address bar
        mockMvc.perform(get("/ui/me/timesheet").session(emp).param("week", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("That link isn&#39;t valid")));

        // Viewing a future week is allowed (read-only planning), logging into it is not
        mockMvc.perform(get("/ui/me/timesheet").session(emp).param("week", LocalDate.now().plusWeeks(3).toString()))
                .andExpect(status().isOk());
        mockMvc.perform(entry(emp, LocalDate.now().plusDays(7), bench, "2", "<b>x</b>"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("errorMessage", containsString("future")));

        // Form-level validation: missing project and hours
        mockMvc.perform(post("/ui/me/timesheet/entries").session(emp).with(csrf()).param("workDate", monday.toString())
                        .param("workLocation", "ON_SITE").param("billingType", "MONETIZED"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("entryForm", "projectId", "hours"));

        // HTML in the description is stored but rendered escaped
        mockMvc.perform(entry(emp, monday, bench, "4", "<script>alert(1)</script>"))
                .andExpect(status().is3xxRedirection());
        mockMvc.perform(get("/ui/me/timesheet").session(emp).param("week", monday.toString()))
                .andExpect(content().string(containsString("&lt;script&gt;alert(1)&lt;/script&gt;")))
                .andExpect(content().string(not(containsString("<script>alert(1)</script>"))));

        // Missing CSRF on a form post is refused
        mockMvc.perform(post("/ui/me/timesheet/submit").session(emp).param("week", monday.toString()))
                .andExpect(status().isForbidden());

        // Delete works while editable
        mockMvc.perform(entry(emp, monday.plusDays(1), bench, "3", "extra")).andExpect(status().is3xxRedirection());
        long extraId = timesheetEntryRepository.findAll().stream()
                .filter(e -> "extra".equals(e.getDescription())).findFirst().orElseThrow().getId();
        mockMvc.perform(post("/ui/me/timesheet/entries/" + extraId + "/delete").session(emp).with(csrf()).param("week", monday.toString()))
                .andExpect(flash().attributeExists("successMessage"));

        // Submit, then deleting is blocked
        mockMvc.perform(post("/ui/me/timesheet/submit").session(emp).with(csrf()).param("week", monday.toString()))
                .andExpect(flash().attributeExists("successMessage"));
        long remainingId = timesheetEntryRepository.findAll().get(0).getId();
        mockMvc.perform(post("/ui/me/timesheet/entries/" + remainingId + "/delete").session(emp).with(csrf()).param("week", monday.toString()))
                .andExpect(flash().attributeExists("errorMessage"));

        // Employees can't use the HR review pages
        long sheetId = timesheetRepository.findAll().get(0).getId();
        mockMvc.perform(get("/ui/hr/timesheets").session(emp)).andExpect(status().isForbidden());
        mockMvc.perform(post("/ui/hr/timesheets/" + sheetId + "/approve").session(emp).with(csrf())).andExpect(status().isForbidden());

        // HR: returning without a reason is refused in the UI; unknown sheet is a 404 page; bad week is a 400 page
        mockMvc.perform(hr(post("/ui/hr/timesheets/" + sheetId + "/reject")).param("comment", ""))
                .andExpect(redirectedUrl("/ui/hr/timesheets/" + sheetId))
                .andExpect(flash().attribute("errorMessage", containsString("comment")));
        mockMvc.perform(hr(get("/ui/hr/timesheets/999999")))
                .andExpect(status().isNotFound());
        mockMvc.perform(hr(get("/ui/hr/timesheets").param("week", "2026-13-40")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(hr(get("/ui/hr/timesheets/export").param("week", "nope")))
                .andExpect(status().isBadRequest());

        // Exited employees can't log time
        mira.setStatus(EmployeeStatus.EXITED);
        employeeRepository.save(mira);
        mockMvc.perform(entry(emp, monday.minusWeeks(1), bench, "1", "late"))
                .andExpect(model().attribute("errorMessage", containsString("Exited")));
    }

    @Test
    void projectFormValidatesCodesAndClosingStopsBookings() throws Exception {
        mockMvc.perform(hr(post("/ui/hr/projects")).param("code", "bad code!").param("name", "X").param("defaultBillingType", "MONETIZED"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("projectForm", "code"));
        mockMvc.perform(hr(post("/ui/hr/projects")).param("code", "").param("name", "").param("defaultBillingType", "MONETIZED"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("projectForm", "code", "name"));
        mockMvc.perform(hr(post("/ui/hr/projects")).param("code", "qa-web").param("name", "QA Web").param("defaultBillingType", "MONETIZED"))
                .andExpect(redirectedUrl("/ui/hr/projects"));
        mockMvc.perform(hr(post("/ui/hr/projects")).param("code", "QA-WEB").param("name", "Dup").param("defaultBillingType", "MONETIZED"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("projectForm", "code"));

        Project qa = projectRepository.findAll().stream().filter(p -> p.getCode().equals("QA-WEB")).findFirst().orElseThrow();
        mockMvc.perform(hr(post("/ui/hr/projects/" + qa.getId() + "/active")).param("value", "false"))
                .andExpect(flash().attributeExists("successMessage"));

        MockHttpSession emp = login(EMP, EMP_PASS);
        mockMvc.perform(get("/ui/me/timesheet").session(emp))
                .andExpect(content().string(not(containsString("QA-WEB"))));
        mockMvc.perform(entry(emp, TimesheetService.weekStartOf(LocalDate.now()).minusWeeks(1), qa.getId(), "2", "x"))
                .andExpect(model().attribute("errorMessage", containsString("closed")));
    }

    // ------------------------------------------------------------------
    // Dashboards, audit log, error pages, theme assets
    // ------------------------------------------------------------------

    @Test
    void pagesRenderWithEmptyDataAndShareThemeAssets() throws Exception {
        MockHttpSession emp = login(EMP, EMP_PASS);

        for (String url : Set.of("/ui/hr/dashboard", "/ui/hr/employees", "/ui/hr/timesheets", "/ui/hr/projects",
                "/ui/hr/leaves", "/ui/hr/holidays", "/ui/hr/leave-types", "/ui/hr/onboarding", "/ui/hr/onboarding/templates",
                "/ui/hr/separations", "/ui/hr/separations/templates", "/ui/hr/audit-logs")) {
            mockMvc.perform(hr(get(url)))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("/js/orbit.js")))
                    .andExpect(content().string(containsString("data-theme-toggle")));
        }
        for (String url : Set.of("/ui/me/dashboard", "/ui/me/timesheet", "/ui/me/leaves", "/ui/me/profile",
                "/ui/me/onboarding", "/ui/me/separation")) {
            mockMvc.perform(get(url).session(emp))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("data-theme-toggle")));
        }

        mockMvc.perform(hr(get("/ui/hr/audit-logs").param("action", "TIMESHEET_APPROVED").param("page", "0")))
                .andExpect(status().isOk());
        mockMvc.perform(hr(get("/ui/hr/audit-logs").param("action", "NOT_AN_ACTION")))
                .andExpect(status().isBadRequest());

        // Unknown address -> 404 (the styled error.html is rendered by the container's error
        // dispatch, which MockMvc does not perform; that page is verified in the browser)
        mockMvc.perform(hr(get("/ui/hr/does-not-exist")))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/js/orbit.js")).andExpect(status().isOk());
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private MockHttpServletRequestBuilder hr(MockHttpServletRequestBuilder builder) {
        RequestPostProcessor basic = httpBasic(HR, HR_PASS);
        return builder.with(basic).with(csrf());
    }

    private MockHttpSession login(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/login").with(csrf()).param("email", email).param("password", password))
                .andExpect(redirectedUrl("/dashboard"))
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private MockHttpServletRequestBuilder entry(MockHttpSession session, LocalDate date, long projectId, String hours, String description) {
        return post("/ui/me/timesheet/entries").session(session).with(csrf())
                .param("workDate", date.toString())
                .param("projectId", String.valueOf(projectId))
                .param("hours", hours)
                .param("workLocation", "ON_SITE")
                .param("billingType", "MONETIZED")
                .param("description", description);
    }

    private MockHttpServletRequestBuilder employeeForm(MockHttpServletRequestBuilder builder, int code, String email,
                                                       String phone, LocalDate joining) {
        return builder
                .param("employeeCode", String.valueOf(code))
                .param("firstName", "Kabir")
                .param("lastName", "Das")
                .param("email", email)
                .param("phoneNo", phone)
                .param("department", "Design")
                .param("designation", "Designer")
                .param("salary", "45000")
                .param("joiningDate", joining.toString())
                .param("role", "EMPLOYEE");
    }

    private static LocalDate nextMondayInSameYear() {
        LocalDate d = LocalDate.now().plusWeeks(1);
        while (d.getDayOfWeek().getValue() != 1) {
            d = d.plusDays(1);
        }
        if (d.plusDays(4).getYear() != d.getYear()) {
            d = LocalDate.of(d.getYear() + 1, 1, 5);
            while (d.getDayOfWeek().getValue() != 1) {
                d = d.plusDays(1);
            }
        }
        return d;
    }
}
