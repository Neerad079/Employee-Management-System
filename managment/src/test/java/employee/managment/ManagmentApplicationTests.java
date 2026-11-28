package employee.managment;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class ManagmentApplicationTests {

    @Test
    void contextLoads() {
        // Verifies full Spring Boot context startup with Flyway V1 migration + Hibernate ddl-auto=validate
    }
}
