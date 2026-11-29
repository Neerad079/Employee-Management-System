package employee.managment.employee;

import employee.managment.auth.CurrentUserService;
import employee.managment.common.exception.InvalidStateException;
import employee.managment.common.exception.ResourceNotFoundException;
import employee.managment.employee.dto.EmployeeResponse;
import employee.managment.employee.dto.UpdateMyPhoneRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Employee self-service profile operations.
 * Identity is always derived from CurrentUserService, never from client-supplied IDs.
 */
@Service
@Transactional(readOnly = true)
@PreAuthorize("hasRole('EMPLOYEE')")
public class EmployeeProfileService {

    private final EmployeeRepository employeeRepository;
    private final CurrentUserService currentUserService;

    public EmployeeProfileService(
            EmployeeRepository employeeRepository,
            CurrentUserService currentUserService) {
        this.employeeRepository = employeeRepository;
        this.currentUserService = currentUserService;
    }

    public EmployeeResponse getMyProfile() {
        Long employeeId = currentUserService.getCurrentEmployeeId();
        Employee employee = employeeRepository.findWithManagerByEmployeeId(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee profile not found"));
        return EmployeeMapper.toResponse(employee);
    }

    @Transactional
    public EmployeeResponse updateMyPhone(UpdateMyPhoneRequest request) {
        Long employeeId = currentUserService.getCurrentEmployeeId();
        Employee employee = employeeRepository.findWithManagerByEmployeeId(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee profile not found"));

        if (employee.getStatus() == EmployeeStatus.EXITED) {
            throw new InvalidStateException("Exited employee profiles cannot be updated");
        }

        employee.setPhoneNo(request.phoneNo().trim());
        Employee saved = employeeRepository.save(employee);
        return EmployeeMapper.toResponse(saved);
    }
}
