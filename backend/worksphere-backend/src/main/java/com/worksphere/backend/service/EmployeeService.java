package com.worksphere.backend.service;

import com.worksphere.backend.entity.Employee;
import com.worksphere.backend.security.WorkSpherePrincipal;
import org.springframework.data.domain.Sort;
import com.worksphere.backend.repository.UserRepository;
import com.worksphere.backend.repository.EmployeeRepository;
import org.springframework.security.core.context.SecurityContextHolder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.List;

@Service
@RequiredArgsConstructor
public class EmployeeService {
    private final EmployeeRepository repository;
    private final UserRepository userRepository;
    private final ActivityLogService activityLogService;

    public List<EmployeeOption> getOptions(WorkSpherePrincipal principal) {
        if (principal.isEmployee()) {
            Employee employee = principal.getEmployeeId() == null ? null
                    : repository.findById(principal.getEmployeeId()).orElse(null);
            return employee == null ? List.of() : List.of(option(employee, false));
        }
        boolean includeSalary = principal.getModules().contains("Payroll");
        return repository.findAll(Sort.by("firstName", "lastName", "id")).stream()
                .map(employee -> option(employee, includeSalary)).toList();
    }

    public record EmployeeOption(Long id, String firstName, String lastName, Double salary) {}

    private EmployeeOption option(Employee employee, boolean includeSalary) {
        return new EmployeeOption(employee.getId(), employee.getFirstName(), employee.getLastName(),
                includeSalary ? employee.getSalary() : null);
    }

    public Page<Employee> findAll(Pageable pageable) { return repository.findAll(pageable); }
    public List<Employee> findAll() { return repository.findAll(); }
    public Employee findById(Long id) { return repository.findById(id).orElse(null); }

    @Transactional
    public Employee save(Employee entity) {
        boolean isNew = entity.getId() == null;
        Employee saved = repository.save(entity);

        if (isNew) {
            // Log the activity
            String actor = "system";
            try {
                var auth = SecurityContextHolder.getContext().getAuthentication();
                if (auth != null && auth.isAuthenticated()) {
                    actor = auth.getName();
                }
            } catch (Exception ignored) {}

            activityLogService.log(
                "EMPLOYEE_CREATED",
                actor + " added employee " + saved.getFirstName() + " " + saved.getLastName(),
                actor,
                saved.getId()
            );
        }
        return saved;
    }

    @Transactional
    public void deleteById(Long id) {
        Employee emp = repository.findById(id).orElse(null);
        if (emp != null) {
            String actor = "system";
            try {
                var auth = SecurityContextHolder.getContext().getAuthentication();
                if (auth != null) actor = auth.getName();
            } catch (Exception ignored) {}
            activityLogService.log(
                "EMPLOYEE_DELETED",
                actor + " deleted employee " + emp.getFirstName() + " " + emp.getLastName(),
                actor,
                id
            );
        }
        var account = userRepository.findByEmployeeId(id);
        if (account != null) {
            userRepository.delete(account);
            userRepository.flush();
        }
        repository.deleteById(id);
    }
}
