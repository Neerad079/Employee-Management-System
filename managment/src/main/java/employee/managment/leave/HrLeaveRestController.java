package employee.managment.leave;

import employee.managment.leave.dto.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/hr")
public class HrLeaveRestController {

    private final HolidayService holidayService;
    private final LeaveTypeService leaveTypeService;
    private final LeaveBalanceService leaveBalanceService;
    private final LeaveRequestService leaveRequestService;

    public HrLeaveRestController(
            HolidayService holidayService,
            LeaveTypeService leaveTypeService,
            LeaveBalanceService leaveBalanceService,
            LeaveRequestService leaveRequestService) {
        this.holidayService = holidayService;
        this.leaveTypeService = leaveTypeService;
        this.leaveBalanceService = leaveBalanceService;
        this.leaveRequestService = leaveRequestService;
    }

    // ---------- Holidays ----------

    @GetMapping("/holidays")
    public ResponseEntity<List<HolidayResponse>> listHolidays(
            @RequestParam(value = "year", required = false) Integer year) {
        List<HolidayResponse> holidays = year != null
                ? holidayService.getHolidaysForYear(year)
                : holidayService.getAllHolidays();
        return ResponseEntity.ok(holidays);
    }

    @PostMapping("/holidays")
    public ResponseEntity<HolidayResponse> createHoliday(@Valid @RequestBody HolidayRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(holidayService.createHoliday(request));
    }

    @PutMapping("/holidays/{id}")
    public ResponseEntity<HolidayResponse> updateHoliday(
            @PathVariable Long id,
            @Valid @RequestBody HolidayRequest request) {
        return ResponseEntity.ok(holidayService.updateHoliday(id, request));
    }

    @DeleteMapping("/holidays/{id}")
    public ResponseEntity<Void> deleteHoliday(@PathVariable Long id) {
        holidayService.deleteHoliday(id);
        return ResponseEntity.noContent().build();
    }

    // ---------- Leave Types ----------

    @GetMapping("/leave-types")
    public ResponseEntity<List<LeaveTypeResponse>> listLeaveTypes() {
        return ResponseEntity.ok(leaveTypeService.getAllLeaveTypes());
    }

    @PostMapping("/leave-types")
    public ResponseEntity<LeaveTypeResponse> createLeaveType(@Valid @RequestBody LeaveTypeRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(leaveTypeService.createLeaveType(request));
    }

    @PutMapping("/leave-types/{id}")
    public ResponseEntity<LeaveTypeResponse> updateLeaveType(
            @PathVariable Long id,
            @Valid @RequestBody LeaveTypeRequest request) {
        return ResponseEntity.ok(leaveTypeService.updateLeaveType(id, request));
    }

    @DeleteMapping("/leave-types/{id}")
    public ResponseEntity<Void> deleteLeaveType(@PathVariable Long id) {
        leaveTypeService.deleteLeaveType(id);
        return ResponseEntity.noContent().build();
    }

    // ---------- Leave Balances ----------

    @GetMapping("/leave-balances")
    public ResponseEntity<List<LeaveBalanceResponse>> listBalances(
            @RequestParam(value = "year", required = false) Integer year) {
        return ResponseEntity.ok(leaveBalanceService.getBalancesForYear(year));
    }

    @PutMapping("/leave-balances")
    public ResponseEntity<LeaveBalanceResponse> allocateBalance(
            @Valid @RequestBody AllocateBalanceRequest request) {
        return ResponseEntity.ok(leaveBalanceService.allocateOrAdjustBalance(request));
    }

    @PostMapping("/leave-balances/bulk-grant")
    public ResponseEntity<List<LeaveBalanceResponse>> bulkGrant(
            @Valid @RequestBody BulkGrantBalanceRequest request) {
        return ResponseEntity.ok(leaveBalanceService.bulkGrantToActiveEmployees(request));
    }

    // ---------- Leave Requests ----------

    @GetMapping("/leave-requests")
    public ResponseEntity<List<LeaveRequestResponse>> listLeaveRequests(
            @RequestParam(value = "status", required = false) LeaveStatus status) {
        return ResponseEntity.ok(leaveRequestService.getRequests(status));
    }

    @PostMapping("/leave-requests/{id}/approve")
    public ResponseEntity<LeaveRequestResponse> approveLeaveRequest(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) LeaveDecisionRequest body) {
        String comment = body != null ? body.comment() : null;
        return ResponseEntity.ok(leaveRequestService.approveLeaveRequest(id, comment));
    }

    @PostMapping("/leave-requests/{id}/reject")
    public ResponseEntity<LeaveRequestResponse> rejectLeaveRequest(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) LeaveDecisionRequest body) {
        String comment = body != null ? body.comment() : null;
        return ResponseEntity.ok(leaveRequestService.rejectLeaveRequest(id, comment));
    }
}
