package employee.managment.timesheet;

import employee.managment.audit.AuditAction;
import employee.managment.audit.AuditService;
import employee.managment.auth.CurrentUserService;
import employee.managment.auth.CustomUserDetails;
import employee.managment.auth.UserAccount;
import employee.managment.auth.UserAccountRepository;
import employee.managment.common.exception.InvalidStateException;
import employee.managment.common.exception.ResourceNotFoundException;
import employee.managment.employee.Employee;
import employee.managment.employee.EmployeeRepository;
import employee.managment.employee.EmployeeStatus;
import employee.managment.timesheet.dto.EmployeeHoursSummary;
import employee.managment.timesheet.dto.HoursBreakdown;
import employee.managment.timesheet.dto.TimesheetEntryRequest;
import employee.managment.timesheet.dto.TimesheetEntryResponse;
import employee.managment.timesheet.dto.TimesheetReviewRequest;
import employee.managment.timesheet.dto.TimesheetWeekOverview;
import employee.managment.timesheet.dto.TimesheetWeekResponse;
import employee.managment.timesheet.dto.TimesheetWeekRow;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Weekly timesheets: employees log hours per day / project / location / billing type and submit
 * the week; HR reviews (approve or return with a comment) and reads roll-ups for payroll.
 */
@Service
@Transactional(readOnly = true)
public class TimesheetService {

    static final BigDecimal MAX_HOURS_PER_DAY = BigDecimal.valueOf(24);
    private static final BigDecimal QUARTER = new BigDecimal("0.25");
    private static final String ENTITY_TYPE = "TIMESHEET";

    private final TimesheetRepository timesheetRepository;
    private final TimesheetEntryRepository entryRepository;
    private final ProjectRepository projectRepository;
    private final EmployeeRepository employeeRepository;
    private final UserAccountRepository userAccountRepository;
    private final CurrentUserService currentUserService;
    private final AuditService auditService;
    private final Clock clock;

    @Autowired
    public TimesheetService(
            TimesheetRepository timesheetRepository,
            TimesheetEntryRepository entryRepository,
            ProjectRepository projectRepository,
            EmployeeRepository employeeRepository,
            UserAccountRepository userAccountRepository,
            CurrentUserService currentUserService,
            AuditService auditService) {
        this(timesheetRepository, entryRepository, projectRepository, employeeRepository,
                userAccountRepository, currentUserService, auditService, Clock.systemDefaultZone());
    }

    TimesheetService(
            TimesheetRepository timesheetRepository,
            TimesheetEntryRepository entryRepository,
            ProjectRepository projectRepository,
            EmployeeRepository employeeRepository,
            UserAccountRepository userAccountRepository,
            CurrentUserService currentUserService,
            AuditService auditService,
            Clock clock) {
        this.timesheetRepository = timesheetRepository;
        this.entryRepository = entryRepository;
        this.projectRepository = projectRepository;
        this.employeeRepository = employeeRepository;
        this.userAccountRepository = userAccountRepository;
        this.currentUserService = currentUserService;
        this.auditService = auditService;
        this.clock = clock;
    }

    /** Normalises any date to the Monday that starts its week. */
    public static LocalDate weekStartOf(LocalDate date) {
        return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    public LocalDate today() {
        return LocalDate.now(clock);
    }

    // ------------------------------------------------------------------
    // Employee self-service
    // ------------------------------------------------------------------

    @PreAuthorize("hasRole('EMPLOYEE')")
    public TimesheetWeekResponse getMyWeek(LocalDate anyDateInWeek) {
        Long employeeId = currentUserService.getCurrentEmployeeId();
        LocalDate weekStart = weekStartOf(anyDateInWeek != null ? anyDateInWeek : today());
        return loadWeek(employeeId, weekStart);
    }

    @Transactional
    @PreAuthorize("hasRole('EMPLOYEE')")
    public TimesheetEntryResponse addMyEntry(TimesheetEntryRequest request) {
        Long employeeId = currentUserService.getCurrentEmployeeId();
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee profile not found"));

        if (employee.getStatus() == EmployeeStatus.EXITED) {
            throw new InvalidStateException("Exited employees cannot log time");
        }

        LocalDate workDate = request.workDate();
        if (workDate.isAfter(today())) {
            throw new IllegalArgumentException("You can't log hours for a future date");
        }
        if (employee.getJoiningDate() != null && workDate.isBefore(employee.getJoiningDate())) {
            throw new IllegalArgumentException("Work date is before your joining date (" + employee.getJoiningDate() + ")");
        }

        BigDecimal hours = request.hours();
        if (hours == null || hours.signum() <= 0 || hours.compareTo(MAX_HOURS_PER_DAY) > 0) {
            throw new IllegalArgumentException("Hours must be between 0.25 and 24");
        }
        if (hours.remainder(QUARTER).signum() != 0) {
            throw new IllegalArgumentException("Log hours in quarter-hour steps (e.g. 1.25, 7.5, 8)");
        }

        Project project = projectRepository.findById(request.projectId())
                .orElseThrow(() -> new ResourceNotFoundException("Project with id " + request.projectId() + " not found"));
        if (!project.isActive()) {
            throw new InvalidStateException("Project " + project.getCode() + " is closed for time booking");
        }

        LocalDate weekStart = weekStartOf(workDate);
        Timesheet sheet = timesheetRepository.findWithDetailsByEmployee_EmployeeIdAndWeekStart(employeeId, weekStart)
                .orElseGet(() -> Timesheet.builder()
                        .employee(employee)
                        .weekStart(weekStart)
                        .status(TimesheetStatus.DRAFT)
                        .build());

        if (!sheet.getStatus().isEditable()) {
            throw new InvalidStateException("This week's timesheet is " + sheet.getStatus().getDisplayName().toLowerCase()
                    + " and can no longer be changed");
        }

        BigDecimal dayTotal = sheet.getEntries().stream()
                .filter(e -> e.getWorkDate().equals(workDate))
                .map(TimesheetEntry::getHours)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (dayTotal.add(hours).compareTo(MAX_HOURS_PER_DAY) > 0) {
            throw new IllegalArgumentException("That would put " + workDate + " over 24 hours");
        }

        String description = request.description() == null || request.description().isBlank()
                ? null : request.description().trim();

        TimesheetEntry entry = TimesheetEntry.builder()
                .project(project)
                .workDate(workDate)
                .hours(hours)
                .workLocation(request.workLocation())
                .billingType(request.billingType())
                .description(description)
                .build();
        sheet.addEntry(entry);
        timesheetRepository.saveAndFlush(sheet);

        return TimesheetMapper.toEntryResponse(entry);
    }

    @Transactional
    @PreAuthorize("hasRole('EMPLOYEE')")
    public void deleteMyEntry(Long entryId) {
        Long employeeId = currentUserService.getCurrentEmployeeId();
        TimesheetEntry entry = entryRepository.findById(entryId)
                .orElseThrow(() -> new ResourceNotFoundException("Timesheet entry with id " + entryId + " not found"));
        Timesheet sheet = entry.getTimesheet();
        if (!sheet.getEmployee().getEmployeeId().equals(employeeId)) {
            throw new AccessDeniedException("You can only change your own timesheet");
        }
        if (!sheet.getStatus().isEditable()) {
            throw new InvalidStateException("Submitted or approved timesheets can't be changed");
        }
        sheet.removeEntry(entry);
        timesheetRepository.save(sheet);
    }

    @Transactional
    @PreAuthorize("hasRole('EMPLOYEE')")
    public TimesheetWeekResponse submitMyWeek(LocalDate anyDateInWeek) {
        Long employeeId = currentUserService.getCurrentEmployeeId();
        LocalDate weekStart = weekStartOf(anyDateInWeek);
        Timesheet sheet = timesheetRepository.findWithDetailsByEmployee_EmployeeIdAndWeekStart(employeeId, weekStart)
                .orElseThrow(() -> new InvalidStateException("Log some hours before submitting this week"));

        if (!sheet.getStatus().isEditable()) {
            throw new InvalidStateException("This timesheet is already " + sheet.getStatus().getDisplayName().toLowerCase());
        }
        if (sheet.getEntries().isEmpty()) {
            throw new InvalidStateException("Log some hours before submitting this week");
        }

        sheet.setStatus(TimesheetStatus.SUBMITTED);
        sheet.setSubmittedAt(LocalDateTime.now(clock));
        sheet.setReviewedBy(null);
        sheet.setReviewedAt(null);
        timesheetRepository.save(sheet);

        HoursBreakdown totals = HoursBreakdown.of(sheet.getEntries());
        auditService.record(AuditAction.TIMESHEET_SUBMITTED, ENTITY_TYPE, sheet.getId(),
                "Week of " + weekStart + " submitted with " + totals.totalText() + "h ("
                        + totals.monetizedText() + "h monetized)");
        return TimesheetMapper.toWeekResponse(sheet, today());
    }

    /** Current-week snapshot for the employee dashboard; null when the user has no employee profile. */
    @PreAuthorize("hasRole('EMPLOYEE')")
    public TimesheetWeekResponse getMyCurrentWeekOrNull() {
        CustomUserDetails user;
        try {
            user = currentUserService.getCurrentUser();
        } catch (AccessDeniedException ex) {
            return null;
        }
        if (user.getEmployeeId() == null) {
            return null;
        }
        return loadWeek(user.getEmployeeId(), weekStartOf(today()));
    }

    // ------------------------------------------------------------------
    // HR
    // ------------------------------------------------------------------

    @PreAuthorize("hasRole('HR')")
    public TimesheetWeekOverview getWeekOverview(LocalDate anyDateInWeek) {
        LocalDate weekStart = weekStartOf(anyDateInWeek != null ? anyDateInWeek : today());
        Map<Long, Timesheet> sheetsByEmployee = timesheetRepository.findByWeekStart(weekStart).stream()
                .collect(Collectors.toMap(t -> t.getEmployee().getEmployeeId(), Function.identity()));

        List<TimesheetWeekRow> rows = new ArrayList<>();
        HoursBreakdown grand = HoursBreakdown.ZERO;
        for (Employee employee : employeeRepository.findAll(Sort.by("firstName", "lastName"))) {
            Timesheet sheet = sheetsByEmployee.get(employee.getEmployeeId());
            boolean employedThatWeek = employee.getStatus() != EmployeeStatus.EXITED
                    && (employee.getJoiningDate() == null || !employee.getJoiningDate().isAfter(weekStart.plusDays(6)));
            if (sheet == null && !employedThatWeek) {
                continue;
            }
            HoursBreakdown totals = sheet != null ? HoursBreakdown.of(sheet.getEntries()) : HoursBreakdown.ZERO;
            grand = grand.plus(totals);
            rows.add(new TimesheetWeekRow(
                    employee.getEmployeeId(),
                    employee.getEmployeeCode(),
                    employee.getFullName(),
                    employee.getStatus(),
                    sheet != null ? sheet.getId() : null,
                    sheet != null ? sheet.getStatus() : null,
                    totals
            ));
        }
        // Sheets awaiting review float to the top, then by name
        rows.sort(Comparator
                .comparing((TimesheetWeekRow r) -> r.status() != TimesheetStatus.SUBMITTED)
                .thenComparing(TimesheetWeekRow::employeeName, String.CASE_INSENSITIVE_ORDER));

        return new TimesheetWeekOverview(weekStart, weekStart.plusDays(6), rows, grand, countPendingApprovals());
    }

    @PreAuthorize("hasRole('HR')")
    public TimesheetWeekResponse getTimesheet(Long timesheetId) {
        Timesheet sheet = timesheetRepository.findWithDetailsById(timesheetId)
                .orElseThrow(() -> new ResourceNotFoundException("Timesheet with id " + timesheetId + " not found"));
        return TimesheetMapper.toWeekResponse(sheet, today());
    }

    @PreAuthorize("hasRole('HR')")
    public TimesheetWeekResponse getEmployeeWeek(Long employeeId, LocalDate anyDateInWeek) {
        if (!employeeRepository.existsById(employeeId)) {
            throw new ResourceNotFoundException("Employee with id " + employeeId + " not found");
        }
        return loadWeek(employeeId, weekStartOf(anyDateInWeek != null ? anyDateInWeek : today()));
    }

    @Transactional
    @PreAuthorize("hasRole('HR')")
    public TimesheetWeekResponse approve(Long timesheetId, TimesheetReviewRequest review) {
        Timesheet sheet = loadForReview(timesheetId);
        String comment = review != null && review.comment() != null && !review.comment().isBlank()
                ? review.comment().trim() : null;
        applyDecision(sheet, TimesheetStatus.APPROVED, comment);

        HoursBreakdown totals = HoursBreakdown.of(sheet.getEntries());
        auditService.record(AuditAction.TIMESHEET_APPROVED, ENTITY_TYPE, sheet.getId(),
                sheet.getEmployee().getFullName() + " week of " + sheet.getWeekStart() + ": "
                        + totals.totalText() + "h approved (" + totals.monetizedText() + "h monetized)");
        return TimesheetMapper.toWeekResponse(sheet, today());
    }

    @Transactional
    @PreAuthorize("hasRole('HR')")
    public TimesheetWeekResponse reject(Long timesheetId, TimesheetReviewRequest review) {
        if (review == null || review.comment() == null || review.comment().isBlank()) {
            throw new IllegalArgumentException("Add a comment so the employee knows what to fix");
        }
        Timesheet sheet = loadForReview(timesheetId);
        applyDecision(sheet, TimesheetStatus.REJECTED, review.comment().trim());

        auditService.record(AuditAction.TIMESHEET_REJECTED, ENTITY_TYPE, sheet.getId(),
                sheet.getEmployee().getFullName() + " week of " + sheet.getWeekStart()
                        + " returned: " + review.comment().trim());
        return TimesheetMapper.toWeekResponse(sheet, today());
    }

    @PreAuthorize("hasRole('HR')")
    public long countPendingApprovals() {
        return timesheetRepository.countByStatus(TimesheetStatus.SUBMITTED);
    }

    @PreAuthorize("hasRole('HR')")
    public EmployeeHoursSummary getEmployeeMonthSummary(Long employeeId, YearMonth month) {
        List<TimesheetEntry> entries = entryRepository.findByTimesheet_Employee_EmployeeIdAndWorkDateBetween(
                employeeId, month.atDay(1), month.atEndOfMonth());
        HoursBreakdown logged = HoursBreakdown.of(entries);
        HoursBreakdown approved = HoursBreakdown.of(entries.stream()
                .filter(e -> e.getTimesheet().getStatus() == TimesheetStatus.APPROVED)
                .toList());
        return new EmployeeHoursSummary(month, logged, approved);
    }

    /**
     * Payroll export: one CSV line per timesheet entry for the week. Values are quoted and
     * formula-leading characters neutralised so the file is safe to open in a spreadsheet.
     */
    @PreAuthorize("hasRole('HR')")
    public String exportWeekCsv(LocalDate anyDateInWeek) {
        LocalDate weekStart = weekStartOf(anyDateInWeek != null ? anyDateInWeek : today());
        StringBuilder csv = new StringBuilder(
                "Employee Code,Employee,Week Start,Timesheet Status,Date,Project Code,Project,Hours,Location,Billing,Description\n");
        List<Timesheet> sheets = new ArrayList<>(timesheetRepository.findByWeekStart(weekStart));
        sheets.sort(Comparator.comparing(t -> t.getEmployee().getFullName(), String.CASE_INSENSITIVE_ORDER));
        for (Timesheet sheet : sheets) {
            Employee employee = sheet.getEmployee();
            for (TimesheetEntry entry : sheet.getEntries()) {
                csv.append(csvCell(String.valueOf(employee.getEmployeeCode()))).append(',')
                        .append(csvCell(employee.getFullName())).append(',')
                        .append(csvCell(weekStart.toString())).append(',')
                        .append(csvCell(sheet.getStatus().getDisplayName())).append(',')
                        .append(csvCell(entry.getWorkDate().toString())).append(',')
                        .append(csvCell(entry.getProject().getCode())).append(',')
                        .append(csvCell(entry.getProject().getName())).append(',')
                        .append(entry.getHours().toPlainString()).append(',')
                        .append(csvCell(entry.getWorkLocation().getDisplayName())).append(',')
                        .append(csvCell(entry.getBillingType().getDisplayName())).append(',')
                        .append(csvCell(entry.getDescription()))
                        .append('\n');
            }
        }
        return csv.toString();
    }

    // ------------------------------------------------------------------
    // Internals
    // ------------------------------------------------------------------

    private TimesheetWeekResponse loadWeek(Long employeeId, LocalDate weekStart) {
        return timesheetRepository.findWithDetailsByEmployee_EmployeeIdAndWeekStart(employeeId, weekStart)
                .map(sheet -> TimesheetMapper.toWeekResponse(sheet, today()))
                .orElseGet(() -> {
                    Employee employee = employeeRepository.findById(employeeId)
                            .orElseThrow(() -> new ResourceNotFoundException("Employee profile not found"));
                    return TimesheetMapper.emptyWeek(employee, weekStart, today());
                });
    }

    private Timesheet loadForReview(Long timesheetId) {
        Timesheet sheet = timesheetRepository.findWithDetailsById(timesheetId)
                .orElseThrow(() -> new ResourceNotFoundException("Timesheet with id " + timesheetId + " not found"));
        if (!sheet.getStatus().canReview()) {
            throw new InvalidStateException("Only submitted timesheets can be reviewed (this one is "
                    + sheet.getStatus().getDisplayName().toLowerCase() + ")");
        }
        CustomUserDetails reviewer = currentUserService.getCurrentUser();
        if (reviewer.getEmployeeId() != null && reviewer.getEmployeeId().equals(sheet.getEmployee().getEmployeeId())) {
            throw new AccessDeniedException("You cannot review your own timesheet");
        }
        return sheet;
    }

    private void applyDecision(Timesheet sheet, TimesheetStatus decision, String comment) {
        CustomUserDetails reviewer = currentUserService.getCurrentUser();
        UserAccount reviewerAccount = userAccountRepository.findById(reviewer.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Reviewer account not found"));
        sheet.setStatus(decision);
        sheet.setReviewedBy(reviewerAccount);
        sheet.setReviewedAt(LocalDateTime.now(clock));
        sheet.setReviewerComment(comment);
        timesheetRepository.save(sheet);
    }

    static String csvCell(String value) {
        if (value == null) {
            return "\"\"";
        }
        String v = value;
        if (!v.isEmpty() && "=+-@\t\r".indexOf(v.charAt(0)) >= 0) {
            v = "'" + v;
        }
        return "\"" + v.replace("\"", "\"\"") + "\"";
    }
}
