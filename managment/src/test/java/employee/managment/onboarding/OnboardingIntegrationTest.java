package employee.managment.onboarding;

import employee.managment.auth.Role;
import employee.managment.auth.UserAccount;
import employee.managment.auth.UserAccountRepository;
import employee.managment.employee.EmployeeRepository;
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
class OnboardingIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private OnboardingTaskRepository taskRepository;
    @Autowired private UserAccountRepository userAccountRepository;
    @Autowired private EmployeeRepository employeeRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        taskRepository.deleteAll();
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
        taskRepository.deleteAll();
        userAccountRepository.deleteAll();
        employeeRepository.deleteAll();
    }

    @Test
    void creatingEmployeeGeneratesTasksAndVerifyingAllPromotesEmployeeToActive() throws Exception {
        // 1. Default V4 templates exist; HR can add and delete a template
        MvcResult createTpl = mockMvc.perform(post("/api/hr/onboarding/templates")
                        .with(httpBasic("hr@company.com", "HrPass@123"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "Temporary Custom Task", "description": "Test", "owner": "EMPLOYEE", "dueAfterDays": 7}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long tempTplId = objectMapper.readTree(createTpl.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(delete("/api/hr/onboarding/templates/" + tempTplId)
                        .with(httpBasic("hr@company.com", "HrPass@123"))
                        .with(csrf()))
                .andExpect(status().isNoContent());

        // 2. HR creates employee -> ONBOARDING + 4 onboarding tasks auto-generated
        MvcResult createEmp = mockMvc.perform(post("/api/hr/employees")
                        .with(httpBasic("hr@company.com", "HrPass@123"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "employeeCode": 950,
                                  "firstName": "Anika",
                                  "lastName": "Bose",
                                  "email": "anika.bose@company.com",
                                  "phoneNo": "9876543210",
                                  "department": "Engineering",
                                  "designation": "Java Developer",
                                  "salary": 85000.00,
                                  "joiningDate": "2026-06-01"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.employee.status").value("ONBOARDING"))
                .andReturn();

        JsonNode createdJson = objectMapper.readTree(createEmp.getResponse().getContentAsString());
        long employeeId = createdJson.get("employee").get("employeeId").asLong();
        String tempPassword = createdJson.get("temporaryPassword").asString();

        // 3. New employee logs in and changes temp password
        MvcResult loginRes = mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("email", "anika.bose@company.com")
                        .param("password", tempPassword))
                .andExpect(status().is3xxRedirection())
                .andReturn();
        MockHttpSession empSession = (MockHttpSession) loginRes.getRequest().getSession(false);
        assertThat(empSession).isNotNull();

        mockMvc.perform(post("/change-password")
                        .session(empSession)
                        .with(csrf())
                        .param("currentPassword", tempPassword)
                        .param("newPassword", "AnikaSecure@2026")
                        .param("confirmPassword", "AnikaSecure@2026"))
                .andExpect(status().is3xxRedirection());

        // 4. Employee views their 4 tasks (2 EMPLOYEE, 2 HR)
        MvcResult myTasksRes = mockMvc.perform(get("/api/me/onboarding/tasks").session(empSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andReturn();

        JsonNode tasksArray = objectMapper.readTree(myTasksRes.getResponse().getContentAsString());
        long hrTaskId = -1;
        for (JsonNode node : tasksArray) {
            long taskId = node.get("id").asLong();
            String owner = node.get("owner").asString();
            if ("HR".equals(owner)) {
                hrTaskId = taskId;
                // Employee cannot complete HR-owned task -> 403
                mockMvc.perform(post("/api/me/onboarding/tasks/" + taskId + "/complete")
                                .session(empSession)
                                .with(csrf()))
                        .andExpect(status().isForbidden());
            } else {
                // Employee completes their own tasks -> 200 DONE
                mockMvc.perform(post("/api/me/onboarding/tasks/" + taskId + "/complete")
                                .session(empSession)
                                .with(csrf()))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.status").value("DONE"));
            }
        }

        // 5. HR cannot verify a PENDING HR task before marking it DONE -> 409
        mockMvc.perform(post("/api/hr/onboarding/tasks/" + hrTaskId + "/verify")
                        .with(httpBasic("hr@company.com", "HrPass@123"))
                        .with(csrf()))
                .andExpect(status().isConflict());

        // 6. HR completes HR-owned tasks, then verifies all 4 tasks; last verification promotes to ACTIVE
        int verifiedSoFar = 0;
        for (JsonNode node : tasksArray) {
            long taskId = node.get("id").asLong();
            if ("HR".equals(node.get("owner").asString())) {
                mockMvc.perform(post("/api/hr/onboarding/tasks/" + taskId + "/complete")
                                .with(httpBasic("hr@company.com", "HrPass@123"))
                                .with(csrf()))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.status").value("DONE"));
            }

            verifiedSoFar++;
            String expectedEmpStatus = verifiedSoFar == 4 ? "ACTIVE" : "ONBOARDING";
            mockMvc.perform(post("/api/hr/onboarding/tasks/" + taskId + "/verify")
                            .with(httpBasic("hr@company.com", "HrPass@123"))
                            .with(csrf()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("VERIFIED"))
                    .andExpect(jsonPath("$.employeeStatus").value(expectedEmpStatus));
        }

        // 7. Confirm Employee entity is now ACTIVE
        mockMvc.perform(get("/api/hr/employees/" + employeeId)
                        .with(httpBasic("hr@company.com", "HrPass@123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        // 8. Verify Thymeleaf UI pages render cleanly and enforce role separation
        mockMvc.perform(get("/ui/me/onboarding").session(empSession))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Sign Offer Letter")));

        mockMvc.perform(get("/ui/hr/onboarding").session(empSession))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/ui/hr/onboarding?filter=ALL")
                        .with(httpBasic("hr@company.com", "HrPass@123")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Anika Bose")));

        mockMvc.perform(get("/ui/hr/onboarding/employees/" + employeeId)
                        .with(httpBasic("hr@company.com", "HrPass@123")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("100%")));

        mockMvc.perform(get("/ui/hr/onboarding/templates")
                        .with(httpBasic("hr@company.com", "HrPass@123")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Onboarding Task Templates")));
    }
}
