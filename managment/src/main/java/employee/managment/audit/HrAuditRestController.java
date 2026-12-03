package employee.managment.audit;

import employee.managment.audit.dto.AuditLogPageResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/hr/audit-logs")
public class HrAuditRestController {

    private final AuditService auditService;

    public HrAuditRestController(AuditService auditService) {
        this.auditService = auditService;
    }

    @GetMapping
    public AuditLogPageResponse getAuditLogs(
            @RequestParam(value = "action", required = false) AuditAction action,
            @RequestParam(value = "entityType", required = false) String entityType,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "25") int size) {
        return AuditLogPageResponse.from(auditService.getAuditLogs(action, entityType, page, size));
    }
}
