package employee.managment.timesheet;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProjectRepository extends JpaRepository<Project, Long> {

    List<Project> findAllByOrderByActiveDescCodeAsc();

    List<Project> findByActiveTrueOrderByCodeAsc();

    boolean existsByCodeIgnoreCase(String code);
}
