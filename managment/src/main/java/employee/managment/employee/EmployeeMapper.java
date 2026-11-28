package employee.managment.employee;

import employee.managment.employee.dto.EmployeeResponse;

public final class EmployeeMapper {

    private EmployeeMapper() {
    }

    public static EmployeeResponse toResponse(Employee employee) {
        Employee manager = employee.getManager();
        return new EmployeeResponse(
                employee.getEmployeeId(),
                employee.getEmployeeCode(),
                employee.getFirstName(),
                employee.getLastName(),
                employee.getEmail(),
                employee.getPhoneNo(),
                employee.getDepartment(),
                employee.getDesignation(),
                employee.getSalary(),
                employee.getJoiningDate(),
                employee.getStatus(),
                manager != null ? manager.getEmployeeId() : null,
                manager != null ? manager.getFullName() : null,
                employee.getExitDate(),
                employee.getCreatedAt(),
                employee.getUpdatedAt()
        );
    }
}
