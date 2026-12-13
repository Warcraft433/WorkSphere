package com.worksphere.backend.service;

import com.worksphere.backend.entity.Attendance;
import com.worksphere.backend.entity.Employee;
import com.worksphere.backend.repository.AttendanceRepository;
import com.worksphere.backend.repository.EmployeeRepository;
import com.worksphere.backend.security.WorkSpherePrincipal;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AttendanceService {

    private final AttendanceRepository repository;
    private final EmployeeRepository employeeRepository;
    private final ActivityLogService activityLogService;

    public List<Attendance> findAll(WorkSpherePrincipal principal) {
        if (!principal.isEmployee()) {
            return repository.findAll();
        }
        return principal.getEmployeeId() == null ? List.of() : repository.findByEmployeeId(principal.getEmployeeId());
    }

    @Transactional
    public Attendance clockIn(Long employeeId, WorkSpherePrincipal principal) {
        requireEmployeeAccess(principal, employeeId);
        Employee emp = employeeRepository.findForUpdate(employeeId)
                .orElseThrow(() -> new IllegalArgumentException("Employee not found"));

        if (repository.existsByEmployeeIdAndCheckOutIsNull(employeeId)) {
            throw new IllegalStateException("Already clocked in. Please clock out first.");
        }

        LocalDateTime now = LocalDateTime.now();
        Attendance attendance = new Attendance();
        attendance.setEmployee(emp);
        attendance.setWorkDate(now.toLocalDate());
        attendance.setCheckIn(now.toLocalTime());
        attendance.setStatus(Attendance.Status.PRESENT);

        Attendance saved = repository.save(attendance);

        // Log activity
        String actor = getActor();
        activityLogService.log(
            "CLOCK_IN",
            emp.getFirstName() + " " + emp.getLastName() + " clocked in",
            actor,
            employeeId
        );

        return saved;
    }

    @Transactional
    public Attendance clockOut(Long attendanceId, WorkSpherePrincipal principal) {
        Attendance attendance = repository.findForUpdate(attendanceId)
            .orElseThrow(() -> new IllegalArgumentException("Attendance record not found"));

        requireEmployeeAccess(principal, attendance.getEmployee() == null ? null : attendance.getEmployee().getId());
        if (attendance.getCheckOut() != null) {
            throw new IllegalStateException("Already clocked out.");
        }

        LocalDateTime now = LocalDateTime.now();
        LocalTime out = now.toLocalTime();
        attendance.setCheckOut(out);

        long hours = Duration.between(attendance.getWorkDate().atTime(attendance.getCheckIn()), now).toHours();
        attendance.setStatus(hours < 6 ? Attendance.Status.HALF_DAY : Attendance.Status.PRESENT);

        Attendance saved = repository.save(attendance);

        // Log activity
        String actor = getActor();
        String empName = attendance.getEmployee() != null
            ? attendance.getEmployee().getFirstName() + " " + attendance.getEmployee().getLastName()
            : "Unknown";
        activityLogService.log(
            "CLOCK_OUT",
            empName + " clocked out (worked " + hours + "h)",
            actor,
            attendance.getEmployee() != null ? attendance.getEmployee().getId() : null
        );

        return saved;
    }

    private void requireEmployeeAccess(WorkSpherePrincipal principal, Long employeeId) {
        if (principal.isEmployee() && (employeeId == null || !Objects.equals(principal.getEmployeeId(), employeeId))) {
            throw new AccessDeniedException("You can manage only your own attendance.");
        }
    }

    private String getActor() {
        try {
            var auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.isAuthenticated()) return auth.getName();
        } catch (Exception ignored) {}
        return "system";
    }
}
