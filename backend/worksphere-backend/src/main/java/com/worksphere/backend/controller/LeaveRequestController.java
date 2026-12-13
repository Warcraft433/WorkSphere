package com.worksphere.backend.controller;
import com.worksphere.backend.entity.LeaveRequest;
import com.worksphere.backend.dto.EmployeeName;
import java.time.LocalDate;
import java.time.LocalDateTime;
import com.worksphere.backend.service.LeaveRequestService;
import com.worksphere.backend.security.WorkSpherePrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/leaverequests")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class LeaveRequestController {
    private final LeaveRequestService service;

    @GetMapping
    public List<LeaveSummary> getAll(@AuthenticationPrincipal WorkSpherePrincipal principal) {
        return service.findAll(principal).stream().map(LeaveSummary::from).toList();
    }

    @GetMapping("/{id}")
    public LeaveSummary getById(@PathVariable Long id, @AuthenticationPrincipal WorkSpherePrincipal principal) {
        return LeaveSummary.from(service.findById(id, principal));
    }

    @PostMapping
    public LeaveSummary create(@RequestBody LeaveRequest entity, @AuthenticationPrincipal WorkSpherePrincipal principal) {
        return LeaveSummary.from(service.create(entity, principal));
    }

    @PutMapping("/{id}")
    public LeaveSummary update(@PathVariable Long id, @RequestBody LeaveRequest entity,
                               @AuthenticationPrincipal WorkSpherePrincipal principal) {
        return LeaveSummary.from(service.update(id, entity, principal));
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) { service.deleteById(id); }

    public record LeaveSummary(Long id, EmployeeName employee, String leaveType, LocalDate startDate, LocalDate endDate,
                               String reason, LeaveRequest.Status status, LocalDateTime appliedOn) {
        static LeaveSummary from(LeaveRequest leave) {
            return new LeaveSummary(leave.getId(), EmployeeName.from(leave.getEmployee()), leave.getLeaveType(),
                    leave.getStartDate(), leave.getEndDate(), leave.getReason(), leave.getStatus(), leave.getAppliedOn());
        }
    }
}
