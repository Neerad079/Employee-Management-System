package employee.managment.leave;

import employee.managment.common.exception.DuplicateFieldException;
import employee.managment.common.exception.InvalidStateException;
import employee.managment.common.exception.ResourceNotFoundException;
import employee.managment.leave.dto.LeaveTypeRequest;
import employee.managment.leave.dto.LeaveTypeResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class LeaveTypeService {

    private final LeaveTypeRepository leaveTypeRepository;
    private final LeaveBalanceRepository leaveBalanceRepository;
    private final LeaveRequestRepository leaveRequestRepository;

    public LeaveTypeService(
            LeaveTypeRepository leaveTypeRepository,
            LeaveBalanceRepository leaveBalanceRepository,
            LeaveRequestRepository leaveRequestRepository) {
        this.leaveTypeRepository = leaveTypeRepository;
        this.leaveBalanceRepository = leaveBalanceRepository;
        this.leaveRequestRepository = leaveRequestRepository;
    }

    @PreAuthorize("isAuthenticated()")
    public List<LeaveTypeResponse> getAllLeaveTypes() {
        return leaveTypeRepository.findAllByOrderByNameAsc()
                .stream()
                .map(LeaveMapper::toLeaveTypeResponse)
                .toList();
    }

    @PreAuthorize("isAuthenticated()")
    public LeaveTypeResponse getLeaveTypeById(Long id) {
        LeaveType type = leaveTypeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Leave type with id " + id + " not found"));
        return LeaveMapper.toLeaveTypeResponse(type);
    }

    @Transactional
    @PreAuthorize("hasRole('HR')")
    public LeaveTypeResponse createLeaveType(LeaveTypeRequest request) {
        String trimmedName = request.name().trim();
        if (leaveTypeRepository.existsByNameIgnoreCase(trimmedName)) {
            throw new DuplicateFieldException("name", "Leave type '" + trimmedName + "' already exists");
        }

        LeaveType saved = leaveTypeRepository.save(LeaveType.builder()
                .name(trimmedName)
                .yearlyQuota(request.yearlyQuota())
                .carryForward(request.carryForward())
                .build());
        return LeaveMapper.toLeaveTypeResponse(saved);
    }

    @Transactional
    @PreAuthorize("hasRole('HR')")
    public LeaveTypeResponse updateLeaveType(Long id, LeaveTypeRequest request) {
        LeaveType leaveType = leaveTypeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Leave type with id " + id + " not found"));

        String trimmedName = request.name().trim();
        if (leaveTypeRepository.existsByNameIgnoreCaseAndIdNot(trimmedName, id)) {
            throw new DuplicateFieldException("name", "Leave type '" + trimmedName + "' already exists");
        }

        leaveType.setName(trimmedName);
        leaveType.setYearlyQuota(request.yearlyQuota());
        leaveType.setCarryForward(request.carryForward());
        return LeaveMapper.toLeaveTypeResponse(leaveTypeRepository.save(leaveType));
    }

    @Transactional
    @PreAuthorize("hasRole('HR')")
    public void deleteLeaveType(Long id) {
        if (!leaveTypeRepository.existsById(id)) {
            throw new ResourceNotFoundException("Leave type with id " + id + " not found");
        }
        if (leaveBalanceRepository.existsByLeaveType_Id(id) || leaveRequestRepository.existsByLeaveType_Id(id)) {
            throw new InvalidStateException("Cannot delete leave type because balances or leave requests reference it");
        }
        leaveTypeRepository.deleteById(id);
    }
}
