package employee.managment.employee;

import employee.managment.auth.Role;
import employee.managment.auth.UserAccount;
import employee.managment.auth.UserAccountRepository;
import employee.managment.onboarding.OnboardingTaskRepository;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EmployeeLifecycleIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private EmployeeRepository employeeRepository;

    @Autowired
    private OnboardingTaskRepository onboardingTaskRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        onboardingTaskRepository.deleteAll();
        userAccountRepository.deleteAll();
        employeeRepository.deleteAll();

        userAccountRepository.save(UserAccount.builder()
                .email("hr@company.com")
                .passwordHash(passwordEncoder.encode("HrPass@123"))
                .role(Role.HR)
                .enabled(true)
                .mustChangePassword(false)
                .build());
    }

    @AfterEach
    void tearDown() {
        onboardingTaskRepository.deleteAll();
        userAccountRepository.deleteAll();
        employeeRepository.deleteAll();
    }

    @Test
    void fullEmployeeLifecycleFromProvisioningToSelfServiceProfileToExit() throws Exception {
        // 1. HR creates a new employee -> ONBOARDING + linked UserAccount with temporary password
        String createPayload = """
                {
                  "employeeCode": 701,
                  "firstName": "Kiran",
                  "lastName": "Rao",
                  "email": "kiran.rao@company.com",
                  "phoneNo": "9876543210",
                  "department": "Product",
                  "designation": "Product Analyst",
                  "salary": 90000.00,
                  "joiningDate": "2025-02-01"
                }
                """;

        MvcResult createResult = mockMvc.perform(post("/api/hr/employees")
                        .with(httpBasic("hr@company.com", "HrPass@123"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.employee.status").value("ONBOARDING"))
                .andExpect(jsonPath("$.accountEmail").value("kiran.rao@company.com"))
                .andExpect(jsonPath("$.accountRole").value("EMPLOYEE"))
                .andExpect(jsonPath("$.mustChangePassword").value(true))
                .andExpect(jsonPath("$.temporaryPassword").isNotEmpty())
                .andReturn();

        JsonNode createdJson = objectMapper.readTree(createResult.getResponse().getContentAsString());
        long employeeId = createdJson.get("employee").get("employeeId").asLong();
        String tempPassword = createdJson.get("temporaryPassword").asString();

        // 2. Newly created employee logs in with the one-time temp password and is forced to change it
        MvcResult empLogin = mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("email", "kiran.rao@company.com")
                        .param("password", tempPassword))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/dashboard"))
                .andReturn();

        MockHttpSession empSession = (MockHttpSession) empLogin.getRequest().getSession(false);
        assertThat(empSession).isNotNull();

        mockMvc.perform(get("/ui/me/profile").session(empSession))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/change-password"));

        // 3. Employee changes password -> immediately accesses My Profile UI and API
        mockMvc.perform(post("/change-password")
                        .session(empSession)
                        .with(csrf())
                        .param("currentPassword", tempPassword)
                        .param("newPassword", "KiranSecure@2026")
                        .param("confirmPassword", "KiranSecure@2026"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/dashboard"));

        mockMvc.perform(get("/ui/me/profile").session(empSession))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Kiran Rao")))
                .andExpect(content().string(containsString("9876543210")));

        // 4. Employee updates only their phone via /api/me/profile/phone (identity from principal)
        mockMvc.perform(patch("/api/me/profile/phone")
                        .session(empSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"phoneNo": "9123456789"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phoneNo").value("9123456789"))
                .andExpect(jsonPath("$.email").value("kiran.rao@company.com"));

        // Invalid phone rejected with 400
        mockMvc.perform(patch("/api/me/profile/phone")
                        .session(empSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"phoneNo": "12345"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        // 5. HR exercises status state machine: illegal jump rejected (409), valid sequence succeeds
        mockMvc.perform(patch("/api/hr/employees/" + employeeId + "/status")
                        .with(httpBasic("hr@company.com", "HrPass@123"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "EXITED"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        mockMvc.perform(patch("/api/hr/employees/" + employeeId + "/status")
                        .with(httpBasic("hr@company.com", "HrPass@123"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "ACTIVE"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        mockMvc.perform(patch("/api/hr/employees/" + employeeId + "/status")
                        .with(httpBasic("hr@company.com", "HrPass@123"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "NOTICE_PERIOD"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("NOTICE_PERIOD"));

        mockMvc.perform(patch("/api/hr/employees/" + employeeId + "/status")
                        .with(httpBasic("hr@company.com", "HrPass@123"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "EXITED"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EXITED"))
                .andExpect(jsonPath("$.exitDate").isNotEmpty());

        // 6. Exited employee's login account is disabled and cannot log in again
        UserAccount disabledAccount = userAccountRepository.findByEmailIgnoreCase("kiran.rao@company.com").orElseThrow();
        assertThat(disabledAccount.isEnabled()).isFalse();

        mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("email", "kiran.rao@company.com")
                        .param("password", "KiranSecure@2026"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?error"));
    }
}
