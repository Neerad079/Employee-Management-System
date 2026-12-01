package employee.managment.notification;

import employee.managment.leave.LeaveStatus;
import employee.managment.separation.SeparationStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.time.LocalDate;

@Service
public class EmailNotificationService implements NotificationService {

    private static final Logger log = LoggerFactory.getLogger(EmailNotificationService.class);

    private final JavaMailSender mailSender;
    private final boolean mailEnabled;
    private final String fromAddress;

    @Autowired
    public EmailNotificationService(
            ObjectProvider<JavaMailSender> mailSenderProvider,
            @Value("${app.mail.enabled:false}") boolean mailEnabled,
            @Value("${app.mail.from:no-reply@orbit.local}") String fromAddress) {
        this(mailSenderProvider.getIfAvailable(), mailEnabled, fromAddress);
    }

    EmailNotificationService(JavaMailSender mailSender, boolean mailEnabled, String fromAddress) {
        this.mailSender = mailSender;
        this.mailEnabled = mailEnabled;
        this.fromAddress = fromAddress;
    }

    @Override
    public void sendWelcomeEmail(String toEmail, String employeeName) {
        String subject = "Welcome to Orbit - your Employee Lifecycle Portal";
        String body = "Hello " + safeName(employeeName) + ",\n\n"
                + "Your Orbit employee portal account has been created.\n"
                + "Please sign in at /login using the temporary password shared with you by HR "
                + "and change your password immediately after signing in.\n\n"
                + "Regards,\nHR Team";
        sendSafely(toEmail, subject, body);
    }

    @Override
    public void sendOnboardingCompletedEmail(String toEmail, String employeeName) {
        String subject = "Onboarding Complete - Welcome Aboard!";
        String body = "Hello " + safeName(employeeName) + ",\n\n"
                + "All of your onboarding tasks have been verified by HR.\n"
                + "Your employment status is now ACTIVE.\n\n"
                + "Regards,\nHR Team";
        sendSafely(toEmail, subject, body);
    }

    @Override
    public void sendLeaveDecisionEmail(
            String toEmail,
            String employeeName,
            String leaveTypeName,
            LocalDate startDate,
            LocalDate endDate,
            LeaveStatus status,
            String reviewerComment) {

        String subject = "Leave Request " + status.name() + " (" + leaveTypeName + ")";
        StringBuilder body = new StringBuilder()
                .append("Hello ").append(safeName(employeeName)).append(",\n\n")
                .append("Your ").append(leaveTypeName).append(" request from ")
                .append(startDate).append(" to ").append(endDate)
                .append(" has been ").append(status.name()).append(".\n");
        if (reviewerComment != null && !reviewerComment.isBlank()) {
            body.append("HR Comment: ").append(reviewerComment.trim()).append("\n");
        }
        body.append("\nRegards,\nHR Team");
        sendSafely(toEmail, subject, body.toString());
    }

    @Override
    public void sendSeparationStatusEmail(
            String toEmail,
            String employeeName,
            SeparationStatus status,
            LocalDate approvedLastDay,
            String hrComment) {

        String subject = "Separation Request Update: " + status.name();
        StringBuilder body = new StringBuilder()
                .append("Hello ").append(safeName(employeeName)).append(",\n\n")
                .append("Your separation request status has been updated to: ")
                .append(status.name()).append(".\n");
        if (approvedLastDay != null) {
            body.append("Approved Last Working Day: ").append(approvedLastDay).append("\n");
        }
        if (hrComment != null && !hrComment.isBlank()) {
            body.append("HR Comment: ").append(hrComment.trim()).append("\n");
        }
        body.append("\nRegards,\nHR Team");
        sendSafely(toEmail, subject, body.toString());
    }

    private void sendSafely(String toEmail, String subject, String body) {
        if (toEmail == null || toEmail.isBlank()) {
            log.warn("Skipping email notification because recipient address is blank (subject={})", subject);
            return;
        }
        if (!mailEnabled) {
            log.info("[MAIL DISABLED] Skipping email to={} subject=\"{}\"", toEmail, subject);
            return;
        }
        if (mailSender == null) {
            log.warn("app.mail.enabled=true but no JavaMailSender bean is available; skipping email to={} subject=\"{}\"",
                    toEmail, subject);
            return;
        }

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress);
        message.setTo(toEmail);
        message.setSubject(subject);
        message.setText(body);

        try {
            mailSender.send(message);
            log.info("Sent email notification to={} subject=\"{}\"", toEmail, subject);
        } catch (MailException ex) {
            // Never roll back HR/Employee database transactions if SMTP fails
            log.error("Failed to send email notification to={} subject=\"{}\": {}",
                    toEmail, subject, ex.getMessage(), ex);
        }
    }

    private String safeName(String name) {
        return (name == null || name.isBlank()) ? "Team Member" : name.trim();
    }
}
