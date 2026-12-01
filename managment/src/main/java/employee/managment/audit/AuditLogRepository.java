package employee.managment.audit;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    Page<AuditLog> findAllByOrderByCreatedAtDescIdDesc(Pageable pageable);

    Page<AuditLog> findByActionOrderByCreatedAtDescIdDesc(AuditAction action, Pageable pageable);

    Page<AuditLog> findByEntityTypeIgnoreCaseOrderByCreatedAtDescIdDesc(String entityType, Pageable pageable);

    Page<AuditLog> findByActionAndEntityTypeIgnoreCaseOrderByCreatedAtDescIdDesc(
            AuditAction action, String entityType, Pageable pageable);

    List<AuditLog> findTop10ByOrderByCreatedAtDescIdDesc();

    @Query("SELECT DISTINCT a.entityType FROM AuditLog a ORDER BY a.entityType ASC")
    List<String> findDistinctEntityTypes();
}
