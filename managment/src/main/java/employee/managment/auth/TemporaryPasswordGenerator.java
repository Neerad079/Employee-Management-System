package employee.managment.auth;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Generates cryptographically strong one-time temporary passwords using SecureRandom.
 * Excludes visually ambiguous characters (0, O, 1, l, I) for easier first-time login.
 */
@Component
public class TemporaryPasswordGenerator {

    private static final String UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final String LOWER = "abcdefghijkmnopqrstuvwxyz";
    private static final String DIGITS = "23456789";
    private static final String SPECIAL = "@#$%&*!?";
    private static final String ALL = UPPER + LOWER + DIGITS + SPECIAL;
    private static final int PASSWORD_LENGTH = 12;

    private final SecureRandom secureRandom = new SecureRandom();

    public String generate() {
        List<Character> chars = new ArrayList<>(PASSWORD_LENGTH);
        chars.add(randomChar(UPPER));
        chars.add(randomChar(LOWER));
        chars.add(randomChar(DIGITS));
        chars.add(randomChar(SPECIAL));

        for (int i = chars.size(); i < PASSWORD_LENGTH; i++) {
            chars.add(randomChar(ALL));
        }

        Collections.shuffle(chars, secureRandom);
        StringBuilder password = new StringBuilder(PASSWORD_LENGTH);
        for (char c : chars) {
            password.append(c);
        }
        return password.toString();
    }

    private char randomChar(String alphabet) {
        return alphabet.charAt(secureRandom.nextInt(alphabet.length()));
    }
}
