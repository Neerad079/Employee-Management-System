package employee.managment.notification;

import employee.managment.leave.LeaveStatus;
import employee.managment.separation.SeparationStatus;

import java.time.LocalDate;

public interface NotificationService {

    void sendWelcomeEmail(String toEmail, String employeeName);

    void sendOnboardingCompletedEmail(String toEmail, String employeeName);

    void sendLeaveDecisionEmail(
            String toEmail,
            String employeeName,
            String leaveTypeName,
            LocalDate startDate,
            LocalDate endDate,
            LeaveStatus status,
            String reviewerComment
    );

    void sendSeparationStatusEmail(
            String toEmail,
            String employeeName,
            SeparationStatus status,
            LocalDate approvedLastDay,
            String hrComment
    );
}
