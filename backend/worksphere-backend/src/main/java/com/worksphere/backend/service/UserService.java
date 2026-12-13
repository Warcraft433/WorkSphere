package com.worksphere.backend.service;

import com.worksphere.backend.entity.Employee;
import com.worksphere.backend.entity.User;
import com.worksphere.backend.repository.EmployeeRepository;
import com.worksphere.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.Base64;
import java.security.SecureRandom;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserService {
    private static final SecureRandom RANDOM = new SecureRandom();
    private final UserRepository repository;
    private final EmployeeRepository employeeRepository;
    private final PasswordEncoder passwordEncoder;

    public List<User> findAll() { return repository.findAll(); }
    public User findById(Long id) { return repository.findById(id).orElse(null); }

    public User save(User entity) {
        // If this is a new user with a plain (not encoded) password, encode it
        if (entity.getId() == null && entity.getPassword() != null && !entity.getPassword().startsWith("$2a$")) {
            entity.setPassword(passwordEncoder.encode(entity.getPassword()));
        }
        return repository.save(entity);
    }

    public void deleteById(Long id) { repository.deleteById(id); }

    /**
     * Creates a SUB_ADMIN account. Only ADMIN should call this.
     */
    public User createSubAdmin(String username, String rawPassword, String allowedModules) {
        if (repository.findByUsername(username) != null) {
            throw new IllegalArgumentException("Username already exists: " + username);
        }
        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(rawPassword));
        user.setRole(User.Role.SUB_ADMIN);
        user.setStatus(true);
        user.setMustChangePassword(true);
        user.setAllowedModules(allowedModules);
        return repository.save(user);
    }

    /**
     * Updates the modules a SUB_ADMIN can access.
     */
    public User updateAllowedModules(Long userId, String modules) {
        User user = repository.findById(userId)
            .orElseThrow(() -> new IllegalArgumentException("User not found"));
        user.setAllowedModules(modules);
        return repository.save(user);
    }

    @Transactional
    public EmployeeLogin enableEmployeeLogin(Long employeeId) {
        Employee employee = employeeRepository.findForUpdate(employeeId)
                .orElseThrow(() -> new IllegalArgumentException("Employee not found"));
        User user = repository.findByEmployeeId(employeeId);
        if (user == null) {
            user = new User();
            user.setEmployee(employee);
            String username = "EMP" + String.format("%03d", employeeId);
            user.setUsername(repository.findByUsername(username) == null ? username : employee.getEmail());
            user.setRole(User.Role.EMPLOYEE);
        } else if (user.getRole() != User.Role.EMPLOYEE) {
            throw new IllegalArgumentException("This employee record is linked to a staff account.");
        }

        byte[] random = new byte[18];
        RANDOM.nextBytes(random);
        String temporaryPassword = Base64.getUrlEncoder().withoutPadding().encodeToString(random);
        user.setStatus(true);
        user.setMustChangePassword(true);
        user.setPassword(passwordEncoder.encode(temporaryPassword));
        User saved = repository.save(user);
        return new EmployeeLogin(saved.getId(), saved.getUsername(), temporaryPassword);
    }

    public record EmployeeLogin(Long id, String username, String temporaryPassword) {}

    public void changePassword(String username, String currentPassword, String newPassword) {
        if (currentPassword == null || newPassword == null || newPassword.length() < 6) {
            throw new IllegalArgumentException("Enter your current password and a new password of at least 6 characters.");
        }
        User user = repository.findByUsername(username);
        if (user == null) {
            throw new IllegalArgumentException("User not found");
        }
        if (!passwordEncoder.matches(currentPassword, user.getPassword())) {
            throw new IllegalArgumentException("Incorrect current password");
        }
        user.setPassword(passwordEncoder.encode(newPassword));
        user.setMustChangePassword(false);
        repository.save(user);
    }

    public User toggleStatus(Long id, boolean status) {
        User user = repository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("User not found"));
        user.setStatus(status);
        return repository.save(user);
    }
}
