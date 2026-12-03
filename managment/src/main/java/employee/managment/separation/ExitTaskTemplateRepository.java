package employee.managment.separation;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ExitTaskTemplateRepository extends JpaRepository<ExitTaskTemplate, Long> {

    List<ExitTaskTemplate> findAllByOrderByDueAfterDaysAscIdAsc();
}
