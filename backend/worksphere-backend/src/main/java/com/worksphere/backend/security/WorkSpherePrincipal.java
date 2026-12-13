package com.worksphere.backend.security;

import com.worksphere.backend.entity.User;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.Arrays;
import java.util.List;

public final class WorkSpherePrincipal extends org.springframework.security.core.userdetails.User {
    private static final List<String> STAFF_MODULES = List.of(
            "Dashboard", "Employees", "Departments", "Attendance", "Leaves", "Payroll", "Reports", "Documents"
    );

    private final List<String> modules;
    private final Long employeeId;
    private final boolean passwordChangeRequired;

    public WorkSpherePrincipal(User user) {
        super(user.getUsername(), user.getPassword(), Boolean.TRUE.equals(user.getStatus()), true, true, true,
                List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name())));
        this.modules = switch (user.getRole()) {
            case ADMIN, HR -> STAFF_MODULES;
            case EMPLOYEE -> List.of("Attendance", "Leaves");
            case SUB_ADMIN -> assignedModules(user.getAllowedModules());
        };
        this.employeeId = user.getEmployee() == null ? null : user.getEmployee().getId();
        this.passwordChangeRequired = Boolean.TRUE.equals(user.getMustChangePassword());
    }

    private static List<String> assignedModules(String allowedModules) {
        if (allowedModules == null) {
            return List.of();
        }
        var assignments = Arrays.stream(allowedModules.split(",")).map(String::trim).toList();
        return STAFF_MODULES.stream()
                .filter(module -> assignments.stream().anyMatch(module::equalsIgnoreCase))
                .toList();
    }

    public List<String> getModules() {
        return modules;
    }

    public boolean isEmployee() {
        return getAuthorities().stream().anyMatch(authority -> authority.getAuthority().equals("ROLE_EMPLOYEE"));
    }

    public Long getEmployeeId() {
        return employeeId;
    }

    public boolean isPasswordChangeRequired() {
        return passwordChangeRequired;
    }
}
