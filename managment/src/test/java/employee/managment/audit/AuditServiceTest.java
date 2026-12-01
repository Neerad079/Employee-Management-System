package employee.managment.audit;

import employee.managment.audit.dto.AuditLogResponse;
import employee.managment.auth.CustomUserDetails;
import employee.managment.auth.Role;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuditServiceTest {

    @Mock
    private AuditLogRepository auditLogRepository;

    private AuditService auditService;

    @BeforeEach
    void setUp() {
        auditService = new AuditService(auditLogRepository);
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void recordExtractsCustomUserDetailsActorAndTruncatesLongDetails() {
        CustomUserDetails principal = new CustomUserDetails(
                7L, "hr@company.com", "hash", Role.HR, true, false, null
        );
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, "hash", principal.getAuthorities())
        );

        String longDetails = "x".repeat(1200);
        auditService.record(AuditAction.EMPLOYEE_CREATED, "EMPLOYEE", 42L, longDetails);

        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditLogRepository).save(captor.capture());
        AuditLog saved = captor.getValue();
        assertThat(saved.getActorUserId()).isEqualTo(7L);
        assertThat(saved.getActorEmail()).isEqualTo("hr@company.com");
        assertThat(saved.getAction()).isEqualTo(AuditAction.EMPLOYEE_CREATED);
        assertThat(saved.getEntityType()).isEqualTo("EMPLOYEE");
        assertThat(saved.getEntityId()).isEqualTo(42L);
        assertThat(saved.getDetails()).hasSize(1000).endsWith("...");
    }

    @Test
    void recordFallsBackToSystemWhenUnauthenticated() {
        auditService.record(AuditAction.LOGIN_FAILURE, "USER_ACCOUNT", null, "Bad credentials");

        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditLogRepository).save(captor.capture());
        assertThat(captor.getValue().getActorUserId()).isNull();
        assertThat(captor.getValue().getActorEmail()).isEqualTo("SYSTEM");
    }

    @Test
    void getAuditLogsRoutesCombinedActionAndEntityTypeFilterAndClampsPageSize() {
        AuditLog row = AuditLog.builder()
                .id(1L)
                .actorUserId(7L)
                .actorEmail("hr@company.com")
                .action(AuditAction.LEAVE_APPROVED)
                .entityType("LEAVE_REQUEST")
                .entityId(15L)
                .details("Approved")
                .createdAt(LocalDateTime.of(2026, 12, 1, 10, 0))
                .build();

        when(auditLogRepository.findByActionAndEntityTypeIgnoreCaseOrderByCreatedAtDescIdDesc(
                eq(AuditAction.LEAVE_APPROVED), eq("LEAVE_REQUEST"), any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of(row)));

        Page<AuditLogResponse> result = auditService.getAuditLogs(
                AuditAction.LEAVE_APPROVED, "  LEAVE_REQUEST ", -2, 500
        );

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).actionLabel()).isEqualTo("Leave Approved");

        ArgumentCaptor<PageRequest> pageCaptor = ArgumentCaptor.forClass(PageRequest.class);
        verify(auditLogRepository).findByActionAndEntityTypeIgnoreCaseOrderByCreatedAtDescIdDesc(
                eq(AuditAction.LEAVE_APPROVED), eq("LEAVE_REQUEST"), pageCaptor.capture());
        assertThat(pageCaptor.getValue().getPageNumber()).isEqualTo(0);
        assertThat(pageCaptor.getValue().getPageSize()).isEqualTo(100);
    }
}
