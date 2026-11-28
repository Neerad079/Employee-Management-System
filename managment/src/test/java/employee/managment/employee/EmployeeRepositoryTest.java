package employee.managment.employee;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class EmployeeRepositoryTest {

    @Autowired
    private EmployeeRepository employeeRepository;

    @Test
    void persistsEmployeeWithBigDecimalSalaryManagerAndTimestamps() {
        Employee manager = employeeRepository.saveAndFlush(Employee.builder()
                .employeeCode(200)
                .firstName("Neha")
                .lastName("Verma")
                .email("neha@company.com")
                .phoneNo("9876500001")
                .department("Engineering")
                .designation("Engineering Manager")
                .salary(new BigDecimal("145000.50"))
                .joiningDate(LocalDate.of(2022, 3, 1))
                .status(EmployeeStatus.ACTIVE)
                .build());

        Employee report = employeeRepository.saveAndFlush(Employee.builder()
                .employeeCode(201)
                .firstName("Rohan")
                .lastName("Das")
                .email("rohan@company.com")
                .phoneNo("9876500002")
                .department("Engineering")
                .designation("Software Engineer")
                .salary(new BigDecimal("82500.75"))
                .joiningDate(LocalDate.of(2024, 7, 15))
                .status(EmployeeStatus.ONBOARDING)
                .manager(manager)
                .build());

        Employee loaded = employeeRepository.findWithManagerByEmployeeId(report.getEmployeeId()).orElseThrow();
        assertThat(loaded.getSalary()).isEqualByComparingTo("82500.75");
        assertThat(loaded.getStatus()).isEqualTo(EmployeeStatus.ONBOARDING);
        assertThat(loaded.getManager().getEmployeeId()).isEqualTo(manager.getEmployeeId());
        assertThat(loaded.getCreatedAt()).isNotNull();
        assertThat(loaded.getUpdatedAt()).isNotNull();
    }

    @Test
    void searchAndDuplicateExclusionQueriesWorkCaseInsensitively() {
        Employee emp1 = employeeRepository.saveAndFlush(Employee.builder()
                .employeeCode(301)
                .firstName("Ananya")
                .lastName("Kulkarni")
                .email("ananya@company.com")
                .phoneNo("9123456780")
                .department("Platform")
                .designation("SRE")
                .salary(new BigDecimal("95000.00"))
                .joiningDate(LocalDate.of(2023, 5, 10))
                .status(EmployeeStatus.ACTIVE)
                .build());

        Employee emp2 = employeeRepository.saveAndFlush(Employee.builder()
                .employeeCode(302)
                .firstName("Dev")
                .lastName(null)
                .email("dev@company.com")
                .phoneNo("9123456781")
                .department("Finance")
                .designation("Analyst")
                .salary(new BigDecimal("65000.00"))
                .joiningDate(LocalDate.of(2024, 1, 5))
                .status(EmployeeStatus.EXITED)
                .exitDate(LocalDate.of(2025, 1, 10))
                .build());

        List<Employee> matches = employeeRepository.searchEmployees("platform");
        assertThat(matches).extracting(Employee::getEmployeeCode).containsExactly(301);

        List<Employee> nullLastNameMatches = employeeRepository.searchEmployees("dev");
        assertThat(nullLastNameMatches).extracting(Employee::getEmployeeCode).containsExactly(302);

        assertThat(employeeRepository.existsByEmailIgnoreCase("ANANYA@COMPANY.COM")).isTrue();
        assertThat(employeeRepository.existsByEmailIgnoreCaseAndEmployeeIdNot("ANANYA@COMPANY.COM", emp1.getEmployeeId())).isFalse();
        assertThat(employeeRepository.existsByEmailIgnoreCaseAndEmployeeIdNot("ANANYA@COMPANY.COM", emp2.getEmployeeId())).isTrue();

        assertThat(employeeRepository.findByStatusNotOrderByFirstNameAsc(EmployeeStatus.EXITED))
                .extracting(Employee::getEmployeeCode)
                .containsExactly(301);
    }
}
