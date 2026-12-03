package employee.managment.separation;

import employee.managment.common.exception.ResourceNotFoundException;
import employee.managment.separation.dto.ExitTemplateRequest;
import employee.managment.separation.dto.ExitTemplateResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
@PreAuthorize("hasRole('HR')")
public class ExitTemplateService {

    private final ExitTaskTemplateRepository templateRepository;

    public ExitTemplateService(ExitTaskTemplateRepository templateRepository) {
        this.templateRepository = templateRepository;
    }

    public List<ExitTemplateResponse> getAllTemplates() {
        return templateRepository.findAllByOrderByDueAfterDaysAscIdAsc()
                .stream()
                .map(SeparationMapper::toTemplateResponse)
                .toList();
    }

    @Transactional
    public ExitTemplateResponse createTemplate(ExitTemplateRequest request) {
        ExitTaskTemplate saved = templateRepository.save(ExitTaskTemplate.builder()
                .title(request.title().trim())
                .description(trimToNull(request.description()))
                .owner(request.owner())
                .dueAfterDays(request.dueAfterDays())
                .build());
        return SeparationMapper.toTemplateResponse(saved);
    }

    @Transactional
    public ExitTemplateResponse updateTemplate(Long id, ExitTemplateRequest request) {
        ExitTaskTemplate template = templateRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Exit template with id " + id + " not found"));

        template.setTitle(request.title().trim());
        template.setDescription(trimToNull(request.description()));
        template.setOwner(request.owner());
        template.setDueAfterDays(request.dueAfterDays());
        return SeparationMapper.toTemplateResponse(templateRepository.save(template));
    }

    @Transactional
    public void deleteTemplate(Long id) {
        if (!templateRepository.existsById(id)) {
            throw new ResourceNotFoundException("Exit template with id " + id + " not found");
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
