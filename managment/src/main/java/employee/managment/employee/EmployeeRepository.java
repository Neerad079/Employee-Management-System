package employee.managment.employee;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface EmployeeRepository extends JpaRepository<Employee, Long> {

    @EntityGraph(attributePaths = "manager")
    List<Employee> findAllByOrderByEmployeeIdAsc();

    @EntityGraph(attributePaths = "manager")
    Optional<Employee> findWithManagerByEmployeeId(Long employeeId);

    @EntityGraph(attributePaths = "manager")
    @Query("SELECT e FROM Employee e WHERE " +
            "LOWER(e.firstName) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
            "LOWER(COALESCE(e.lastName, '')) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
            "LOWER(e.email) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
            "LOWER(e.department) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
            "LOWER(e.designation) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "ORDER BY e.employeeId ASC")
    List<Employee> searchEmployees(@Param("keyword") String keyword);

    List<Employee> findByStatusNotOrderByFirstNameAsc(EmployeeStatus status);

    List<Employee> findByStatusOrderByEmployeeIdAsc(EmployeeStatus status);

    long countByStatus(EmployeeStatus status);

    boolean existsByEmployeeCode(Integer employeeCode);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmployeeCodeAndEmployeeIdNot(Integer employeeCode, Long employeeId);

    boolean existsByEmailIgnoreCaseAndEmployeeIdNot(String email, Long employeeId);
}
