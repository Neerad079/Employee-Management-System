package employee.managment.leave;

import employee.managment.leave.dto.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/me")
public class MeLeaveRestController {

    private final HolidayService holidayService;
    private final LeaveTypeService leaveTypeService;
    private final LeaveBalanceService leaveBalanceService;
    private final LeaveRequestService leaveRequestService;

    public MeLeaveRestController(
            HolidayService holidayService,
            LeaveTypeService leaveTypeService,
            LeaveBalanceService leaveBalanceService,
            LeaveRequestService leaveRequestService) {
        this.holidayService = holidayService;
        this.leaveTypeService = leaveTypeService;
        this.leaveBalanceService = leaveBalanceService;
        this.leaveRequestService = leaveRequestService;
    }

    @GetMapping("/holidays")
    public ResponseEntity<List<HolidayResponse>> getHolidays(
            @RequestParam(value = "year", required = false) Integer year) {
        List<HolidayResponse> holidays = year != null
                ? holidayService.getHolidaysForYear(year)
                : holidayService.getAllHolidays();
        return ResponseEntity.ok(holidays);
    }

    @GetMapping("/leave-types")
    public ResponseEntity<List<LeaveTypeResponse>> getLeaveTypes() {
        return ResponseEntity.ok(leaveTypeService.getAllLeaveTypes());
    }

    @GetMapping("/leave-balances")
    public ResponseEntity<List<LeaveBalanceResponse>> getMyBalances(
            @RequestParam(value = "year", required = false) Integer year) {
        return ResponseEntity.ok(leaveBalanceService.getMyBalances(year));
    }

    @GetMapping("/leaves")
    public ResponseEntity<List<LeaveRequestResponse>> getMyLeaveRequests() {
        return ResponseEntity.ok(leaveRequestService.getMyLeaveRequests());
    }

    @PostMapping("/leaves")
    public ResponseEntity<LeaveRequestResponse> applyForLeave(@Valid @RequestBody ApplyLeaveRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(leaveRequestService.applyForLeave(request));
    }

    @PostMapping("/leaves/{id}/cancel")
    public ResponseEntity<LeaveRequestResponse> cancelMyLeave(@PathVariable Long id) {
        return ResponseEntity.ok(leaveRequestService.cancelMyLeaveRequest(id));
    }
}
