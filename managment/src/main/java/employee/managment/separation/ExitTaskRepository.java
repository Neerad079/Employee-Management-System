package employee.managment.separation;

import employee.managment.common.TaskStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ExitTaskRepository extends JpaRepository<ExitTask, Long> {

    @EntityGraph(attributePaths = {"employee", "separationRequest", "verifiedBy"})
    Optional<ExitTask> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"employee", "separationRequest", "verifiedBy"})
    List<ExitTask> findBySeparationRequest_IdOrderByDueDateAscIdAsc(Long separationRequestId);

    long countBySeparationRequest_IdAndStatus(Long separationRequestId, TaskStatus status);
}
