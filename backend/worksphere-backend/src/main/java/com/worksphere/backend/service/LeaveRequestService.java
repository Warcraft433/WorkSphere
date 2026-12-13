package com.worksphere.backend.service;

import com.worksphere.backend.entity.Employee;
import com.worksphere.backend.entity.LeaveRequest;
import com.worksphere.backend.repository.EmployeeRepository;
import com.worksphere.backend.repository.LeaveRequestRepository;
import com.worksphere.backend.security.WorkSpherePrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class LeaveRequestService {
    private final LeaveRequestRepository repository;
    private final EmployeeRepository employeeRepository;

    public List<LeaveRequest> findAll(WorkSpherePrincipal principal) {
        if (!principal.isEmployee()) {
            return repository.findAll();
        }
        return principal.getEmployeeId() == null ? List.of() : repository.findByEmployeeId(principal.getEmployeeId());
    }

    public LeaveRequest findById(Long id, WorkSpherePrincipal principal) {
        LeaveRequest leave = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Leave request not found."));
        requireEmployeeAccess(principal, leave.getEmployee() == null ? null : leave.getEmployee().getId());
        return leave;
    }

    @Transactional
    public LeaveRequest create(LeaveRequest leave, WorkSpherePrincipal principal) {
        leave.setId(null);
        leave.setAppliedOn(LocalDateTime.now());
        if (principal.isEmployee()) {
            leave.setStatus(LeaveRequest.Status.PENDING);
        }
        return save(leave, principal);
    }

    @Transactional
    public LeaveRequest update(Long id, LeaveRequest leave, WorkSpherePrincipal principal) {
        LeaveRequest existing = findById(id, principal);
        leave.setId(id);
        leave.setAppliedOn(existing.getAppliedOn());
        return save(leave, principal);
    }

    private LeaveRequest save(LeaveRequest leave, WorkSpherePrincipal principal) {
        if (leave.getEmployee() == null || leave.getEmployee().getId() == null
                || leave.getStartDate() == null || leave.getEndDate() == null
                || leave.getEndDate().isBefore(leave.getStartDate())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose an employee and a valid leave date range.");
        }

        Long employeeId = leave.getEmployee().getId();
        requireEmployeeAccess(principal, employeeId);
        Employee employee = employeeRepository.findForUpdate(employeeId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Employee not found."));
        leave.setEmployee(employee);
        if (leave.getStatus() == null) {
            leave.setStatus(LeaveRequest.Status.PENDING);
        }

        if (leave.getStatus() != LeaveRequest.Status.REJECTED) {
            boolean overlaps = repository.findByEmployeeIdAndStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                            employeeId, LeaveRequest.Status.APPROVED, leave.getEndDate(), leave.getStartDate())
                    .stream().anyMatch(other -> !other.getId().equals(leave.getId()));
            if (overlaps) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Leave dates overlap with an already approved leave.");
            }
        }
        return repository.save(leave);
    }

    private void requireEmployeeAccess(WorkSpherePrincipal principal, Long employeeId) {
        if (principal.isEmployee() && (employeeId == null || !Objects.equals(principal.getEmployeeId(), employeeId))) {
            throw new AccessDeniedException("You can manage only your own leave requests.");
        }
    }

    public void deleteById(Long id) {
        repository.deleteById(id);
    }
}
