package employee.managment.auth;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TemporaryPasswordGeneratorTest {

    private final TemporaryPasswordGenerator generator = new TemporaryPasswordGenerator();

    @Test
    void generatesStrong12CharTemporaryPasswords() {
        String p1 = generator.generate();
        String p2 = generator.generate();

        assertThat(p1).hasSize(12);
        assertThat(p1).matches(".*[A-Z].*");
        assertThat(p1).matches(".*[a-z].*");
        assertThat(p1).matches(".*[0-9].*");
        assertThat(p1).matches(".*[@#$%&*!?].*");
        assertThat(p1).isNotEqualTo(p2);
    }
}
