package employee.managment.audit;

import employee.managment.audit.dto.AuditLogResponse;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/ui/hr/audit-logs")
public class HrAuditPageController {

    private final AuditService auditService;

    public HrAuditPageController(AuditService auditService) {
        this.auditService = auditService;
    }

    @GetMapping
    public String listAuditLogs(
            @RequestParam(value = "action", required = false) AuditAction action,
            @RequestParam(value = "entityType", required = false) String entityType,
            @RequestParam(value = "page", defaultValue = "0") int page,
            Model model) {

        Page<AuditLogResponse> auditPage = auditService.getAuditLogs(action, entityType, page, 25);
        model.addAttribute("auditPage", auditPage);
        model.addAttribute("selectedAction", action);
        model.addAttribute("selectedEntityType", entityType != null ? entityType.trim() : "");
        model.addAttribute("actions", AuditAction.values());
        model.addAttribute("entityTypes", auditService.getEntityTypes());
        return "hr/audit-logs";
    }
}
