package employee.managment.notification;

import employee.managment.leave.LeaveStatus;
import employee.managment.separation.SeparationStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class EmailNotificationServiceTest {

    @Mock
    private JavaMailSender mailSender;

    @Test
    void doesNotSendWhenMailDisabled() {
        EmailNotificationService service = new EmailNotificationService(mailSender, false, "hr@portal.local");

        service.sendWelcomeEmail("emp@company.com", "Aarav");

        verifyNoInteractions(mailSender);
    }

    @Test
    void sendsSimpleMailMessageWhenEnabledAndOmitsRawPasswords() {
        EmailNotificationService service = new EmailNotificationService(mailSender, true, "hr@portal.local");

        service.sendWelcomeEmail("emp@company.com", "Aarav");

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        SimpleMailMessage msg = captor.getValue();
        assertThat(msg.getFrom()).isEqualTo("hr@portal.local");
        assertThat(msg.getTo()).containsExactly("emp@company.com");
        assertThat(msg.getSubject()).contains("Welcome");
        assertThat(msg.getText()).contains("temporary password shared with you by HR");
    }

    @Test
    void swallowsMailExceptionSoCallerTransactionDoesNotFail() {
        EmailNotificationService service = new EmailNotificationService(mailSender, true, "hr@portal.local");
        doThrow(new MailSendException("SMTP down")).when(mailSender).send(any(SimpleMailMessage.class));

        assertThatCode(() -> service.sendLeaveDecisionEmail(
                "emp@company.com",
                "Aarav",
                "Annual Leave",
                LocalDate.of(2027, 2, 10),
                LocalDate.of(2027, 2, 12),
                LeaveStatus.APPROVED,
                "Enjoy!"
        )).doesNotThrowAnyException();

        assertThatCode(() -> service.sendSeparationStatusEmail(
                "emp@company.com",
                "Aarav",
                SeparationStatus.ACCEPTED,
                LocalDate.of(2027, 4, 30),
                "Approved"
        )).doesNotThrowAnyException();
    }
}
