package employee.managment.onboarding;

import employee.managment.common.exception.ResourceNotFoundException;
import employee.managment.onboarding.dto.OnboardingTemplateRequest;
import employee.managment.onboarding.dto.OnboardingTemplateResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
@PreAuthorize("hasRole('HR')")
public class OnboardingTemplateService {

    private final OnboardingTaskTemplateRepository templateRepository;

    public OnboardingTemplateService(OnboardingTaskTemplateRepository templateRepository) {
        this.templateRepository = templateRepository;
    }

    public List<OnboardingTemplateResponse> getAllTemplates() {
        return templateRepository.findAllByOrderByDueAfterDaysAscIdAsc()
                .stream()
                .map(OnboardingMapper::toTemplateResponse)
                .toList();
    }

    @Transactional
    public OnboardingTemplateResponse createTemplate(OnboardingTemplateRequest request) {
        OnboardingTaskTemplate saved = templateRepository.save(OnboardingTaskTemplate.builder()
                .title(request.title().trim())
                .description(trimToNull(request.description()))
                .owner(request.owner())
                .dueAfterDays(request.dueAfterDays())
                .build());
        return OnboardingMapper.toTemplateResponse(saved);
    }

    @Transactional
    public OnboardingTemplateResponse updateTemplate(Long id, OnboardingTemplateRequest request) {
        OnboardingTaskTemplate template = templateRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Onboarding template with id " + id + " not found"));

        template.setTitle(request.title().trim());
        template.setDescription(trimToNull(request.description()));
        template.setOwner(request.owner());
        template.setDueAfterDays(request.dueAfterDays());
        return OnboardingMapper.toTemplateResponse(templateRepository.save(template));
    }

    @Transactional
    public void deleteTemplate(Long id) {
        if (!templateRepository.existsById(id)) {
            throw new ResourceNotFoundException("Onboarding template with id " + id + " not found");
        }
        templateRepository.deleteById(id);
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
