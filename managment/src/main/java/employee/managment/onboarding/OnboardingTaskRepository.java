package employee.managment.onboarding;

import employee.managment.common.TaskStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface OnboardingTaskRepository extends JpaRepository<OnboardingTask, Long> {

    @EntityGraph(attributePaths = {"employee", "verifiedBy"})
    Optional<OnboardingTask> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"employee", "verifiedBy"})
    List<OnboardingTask> findByEmployee_EmployeeIdOrderByDueDateAscIdAsc(Long employeeId);

    @EntityGraph(attributePaths = {"employee", "verifiedBy"})
    List<OnboardingTask> findAllByOrderByEmployee_EmployeeIdAscDueDateAscIdAsc();

    long countByEmployee_EmployeeId(Long employeeId);

    long countByEmployee_EmployeeIdAndStatus(Long employeeId, TaskStatus status);

    long countByEmployee_EmployeeIdAndStatusNot(Long employeeId, TaskStatus status);
}
