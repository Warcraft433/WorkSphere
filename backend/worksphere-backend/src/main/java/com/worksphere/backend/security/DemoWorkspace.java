package com.worksphere.backend.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tools.jackson.databind.json.JsonMapper;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Locale;

public final class DemoWorkspace {
    public static final List<String> MODULES = List.of("Dashboard", "Employees", "Departments");
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private record Employee(int id, String firstName, String lastName, String department,
                            boolean clockedIn, String email, String hireDate) {}
    private static final List<Employee> PEOPLE = List.of(
            new Employee(1, "Alex", "Morgan", "Engineering", true, "alex@example.com", "2024-02-12"),
            new Employee(2, "Riya", "Patel", "Sales", false, "riya@example.com", "2025-05-06"));
    private static final List<?> DEPARTMENTS = List.of(
            Map.of("id", 1, "name", "Engineering", "location", "San Francisco"),
            Map.of("id", 2, "name", "Sales", "location", "Chicago"));

    private DemoWorkspace() {}

    static void respond(HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.setHeader("Cache-Control", "no-store");
        String path = request.getRequestURI();
        Object data = "GET".equals(request.getMethod()) ? switch (path) {
            case "/api/users/me/access" -> Map.of("modules", MODULES, "passwordChangeRequired", false);
            case "/api/dashboard/stats" -> Map.of("totalEmployees", PEOPLE.size(), "totalDepartments",
                    DEPARTMENTS.size(), "pendingLeaves", 0, "presentToday", 1, "clockedIn", 1);
            case "/api/dashboard/activity" -> List.of();
            case "/api/dashboard/employees" -> {
                String search = request.getParameter("search");
                yield PEOPLE.stream().filter(person -> search == null ||
                        (person.firstName + " " + person.lastName).toLowerCase(Locale.ROOT)
                                .contains(search.toLowerCase(Locale.ROOT))).toList();
            }
            case "/api/employees" -> Map.of("content", PEOPLE, "totalPages", 1, "number", 0);
            case "/api/departments" -> DEPARTMENTS;
            default -> null;
        } : null;
        if (data == null) {
            response.setStatus(403);
            response.setContentType("text/plain");
            response.getWriter().write("Demo admin account cannot be modified");
            return;
        }
        response.setContentType("application/json");
        response.getWriter().write(JSON.writeValueAsString(data));
    }
}
