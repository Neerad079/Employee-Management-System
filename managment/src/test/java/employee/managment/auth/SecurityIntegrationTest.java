package employee.managment.auth;

import employee.managment.employee.EmployeeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private EmployeeService employeeService;

    @BeforeEach
    void setUpUsers() {
        userAccountRepository.deleteAll();

        userAccountRepository.save(UserAccount.builder()
                .email("hr@company.com")
                .passwordHash(passwordEncoder.encode("HrPass@123"))
                .role(Role.HR)
                .enabled(true)
                .mustChangePassword(false)
                .build());

        userAccountRepository.save(UserAccount.builder()
                .email("emp@company.com")
                .passwordHash(passwordEncoder.encode("EmpPass@123"))
                .role(Role.EMPLOYEE)
                .enabled(true)
                .mustChangePassword(false)
                .build());

        userAccountRepository.save(UserAccount.builder()
                .email("disabled@company.com")
                .passwordHash(passwordEncoder.encode("Disabled@123"))
                .role(Role.EMPLOYEE)
                .enabled(false)
                .mustChangePassword(false)
                .build());

        userAccountRepository.save(UserAccount.builder()
                .email("newjoiner@company.com")
                .passwordHash(passwordEncoder.encode("TempPass@123"))
                .role(Role.EMPLOYEE)
                .enabled(true)
                .mustChangePassword(true)
                .build());
    }

    @Test
    void anonymousUserIsRedirectedToLoginForUiAndGets401JsonForApi() throws Exception {
        mockMvc.perform(get("/ui/hr/employees"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        mockMvc.perform(get("/dashboard"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        mockMvc.perform(get("/api/hr/employees"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    @WithMockUser(username = "emp@company.com", roles = "EMPLOYEE")
    void employeeGets403OnHrUiAndHrApiButCanAccessEmployeePortal() throws Exception {
        mockMvc.perform(get("/ui/hr/employees"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/hr/employees"))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(get("/ui/me/dashboard"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("My Portal")))
                .andExpect(content().string(not(containsString("/ui/hr/employees"))));
    }

    @Test
    @WithMockUser(username = "hr@company.com", roles = "HR")
    void hrGets403OnEmployeeEndpointsAndCanAccessHrEndpoints() throws Exception {
        mockMvc.perform(get("/ui/me/dashboard"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/me/account"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(get("/ui/hr/employees"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Employee Directory")));
    }

    @Test
    void formLoginRedirectsByRole() throws Exception {
        MvcResult hrLogin = mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("email", "hr@company.com")
                        .param("password", "HrPass@123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/dashboard"))
                .andReturn();

        MockHttpSession hrSession = (MockHttpSession) hrLogin.getRequest().getSession(false);
        assertThat(hrSession).isNotNull();

        mockMvc.perform(get("/dashboard").session(hrSession))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/ui/hr/employees"));

        MvcResult empLogin = mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("email", "emp@company.com")
                        .param("password", "EmpPass@123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/dashboard"))
                .andReturn();

        MockHttpSession empSession = (MockHttpSession) empLogin.getRequest().getSession(false);
        assertThat(empSession).isNotNull();

        mockMvc.perform(get("/dashboard").session(empSession))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/ui/me/dashboard"));
    }

    @Test
    void disabledUserCannotLogIn() throws Exception {
        mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("email", "disabled@company.com")
                        .param("password", "Disabled@123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?error"));
    }

    @Test
    void userWithMustChangePasswordIsForcedToChangePasswordBeforeAccessingPortal() throws Exception {
        MvcResult loginResult = mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("email", "newjoiner@company.com")
                        .param("password", "TempPass@123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/dashboard"))
                .andReturn();

        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
        assertThat(session).isNotNull();

        // Any UI page redirects to /change-password
        mockMvc.perform(get("/dashboard").session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/change-password"));

        mockMvc.perform(get("/ui/me/dashboard").session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/change-password"));

        // API requests get 403 JSON while password change is pending
        mockMvc.perform(get("/api/me/account").session(session))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.message").value(containsString("Password change required")));

        // /change-password itself is accessible
        mockMvc.perform(get("/change-password").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("must change your temporary password")));

        // Changing password clears mustChangePassword and updates the active session
        mockMvc.perform(post("/change-password")
                        .session(session)
                        .with(csrf())
                        .param("currentPassword", "TempPass@123")
                        .param("newPassword", "NewSecure@2026")
                        .param("confirmPassword", "NewSecure@2026"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/dashboard"));

        UserAccount updated = userAccountRepository.findByEmailIgnoreCase("newjoiner@company.com").orElseThrow();
        assertThat(updated.isMustChangePassword()).isFalse();
        assertThat(passwordEncoder.matches("NewSecure@2026", updated.getPasswordHash())).isTrue();

        // Now /dashboard and /api/me/account work immediately in the same session
        mockMvc.perform(get("/dashboard").session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/ui/me/dashboard"));

        mockMvc.perform(get("/api/me/account").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("newjoiner@company.com"))
                .andExpect(jsonPath("$.mustChangePassword").value(false));
    }

    @Test
    void apiSupportsHttpBasicAndRequiresCsrfOnMutatingRequests() throws Exception {
        mockMvc.perform(get("/api/hr/employees")
                        .with(httpBasic("hr@company.com", "HrPass@123")))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/csrf")
                        .with(httpBasic("hr@company.com", "HrPass@123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.headerName").value("X-CSRF-TOKEN"))
                .andExpect(jsonPath("$.token").isNotEmpty());

        String invalidPayload = "{}";
        // Without CSRF -> 403
        mockMvc.perform(post("/api/hr/employees")
                        .with(httpBasic("hr@company.com", "HrPass@123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidPayload))
                .andExpect(status().isForbidden());

        // With CSRF -> passes security filter and reaches validation (400)
        mockMvc.perform(post("/api/hr/employees")
                        .with(httpBasic("hr@company.com", "HrPass@123"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidPayload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @WithMockUser(username = "emp@company.com", roles = "EMPLOYEE")
    void methodSecurityBlocksEmployeeFromCallingHrServiceDirectly() {
        assertThatThrownBy(() -> employeeService.getAllEmployees())
                .isInstanceOf(AccessDeniedException.class);
    }
}
