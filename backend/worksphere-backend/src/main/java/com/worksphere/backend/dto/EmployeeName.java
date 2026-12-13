package com.worksphere.backend.dto;

import com.worksphere.backend.entity.Employee;

public record EmployeeName(Long id, String firstName, String lastName) {
    public static EmployeeName from(Employee employee) {
        return employee == null ? null : new EmployeeName(employee.getId(), employee.getFirstName(), employee.getLastName());
    }
}
