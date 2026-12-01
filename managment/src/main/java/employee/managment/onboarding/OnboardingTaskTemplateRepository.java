package employee.managment.onboarding;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface OnboardingTaskTemplateRepository extends JpaRepository<OnboardingTaskTemplate, Long> {

    List<OnboardingTaskTemplate> findAllByOrderByDueAfterDaysAscIdAsc();
}
