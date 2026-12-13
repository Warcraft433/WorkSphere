package com.worksphere.backend.controller;

import com.worksphere.backend.entity.Attendance;
import com.worksphere.backend.dto.EmployeeName;
import java.time.LocalDate;
import java.time.LocalTime;
import com.worksphere.backend.service.AttendanceService;
import com.worksphere.backend.security.WorkSpherePrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/attendances")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class AttendanceController {
    
    private final AttendanceService service;

    @GetMapping
    public List<AttendanceSummary> getAll(@AuthenticationPrincipal WorkSpherePrincipal principal) {
        return service.findAll(principal).stream().map(AttendanceSummary::from).toList();
    }

    @PostMapping("/clock-in/{employeeId}")
    public ResponseEntity<?> clockIn(@PathVariable Long employeeId, @AuthenticationPrincipal WorkSpherePrincipal principal) {
        try {
            return ResponseEntity.ok(AttendanceSummary.from(service.clockIn(employeeId, principal)));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @PostMapping("/clock-out/{id}")
    public ResponseEntity<?> clockOut(@PathVariable Long id, @AuthenticationPrincipal WorkSpherePrincipal principal) {
        try {
            return ResponseEntity.ok(AttendanceSummary.from(service.clockOut(id, principal)));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }
    public record AttendanceSummary(Long id, EmployeeName employee, LocalDate workDate, LocalTime checkIn,
                                    LocalTime checkOut, Attendance.Status status) {
        static AttendanceSummary from(Attendance attendance) {
            return new AttendanceSummary(attendance.getId(), EmployeeName.from(attendance.getEmployee()),
                    attendance.getWorkDate(), attendance.getCheckIn(), attendance.getCheckOut(), attendance.getStatus());
        }
    }
}
