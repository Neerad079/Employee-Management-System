package employee.managment.separation;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface SeparationRequestRepository extends JpaRepository<SeparationRequest, Long> {

    @EntityGraph(attributePaths = "employee")
    Optional<SeparationRequest> findWithEmployeeById(Long id);

    @EntityGraph(attributePaths = "employee")
    List<SeparationRequest> findByEmployee_EmployeeIdOrderByCreatedAtDesc(Long employeeId);

    @EntityGraph(attributePaths = "employee")
    List<SeparationRequest> findByStatusOrderByCreatedAtAsc(SeparationStatus status);

    @EntityGraph(attributePaths = "employee")
    List<SeparationRequest> findByStatusInOrderByCreatedAtAsc(Collection<SeparationStatus> statuses);

    @EntityGraph(attributePaths = "employee")
    List<SeparationRequest> findAllByOrderByCreatedAtDesc();

    boolean existsByEmployee_EmployeeIdAndStatusIn(Long employeeId, Collection<SeparationStatus> statuses);

    long countByStatusIn(Collection<SeparationStatus> statuses);
}
