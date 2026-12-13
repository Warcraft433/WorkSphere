package com.worksphere.backend;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.worksphere.backend.entity.Employee;
import com.worksphere.backend.repository.EmployeeRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class WorkSphereWorkflowTests {
    @TempDir
    static Path documentsDirectory;

    @DynamicPropertySource
    static void documentStorage(DynamicPropertyRegistry registry) {
        registry.add("worksphere.documents.directory", documentsDirectory::toString);
    }

    @Autowired
    private MockMvc mvc;
    @Autowired
    private EmployeeRepository employees;
    private final ObjectMapper json = new ObjectMapper();

    @Test
    void delegatedAccountRequiresPasswordChangeAndModuleAssignmentsApplyImmediately() throws Exception {
        String admin = login("admin", "admin123");
        long id = idOf(mvc.perform(post("/api/users/sub-admin").header(HttpHeaders.AUTHORIZATION, admin)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"username":"report-delegate","password":"temporary123","allowedModules":" Reports "}
                        """)));
        String temporary = login("report-delegate", "temporary123");

        mvc.perform(get("/api/users/me/access").header(HttpHeaders.AUTHORIZATION, temporary))
                .andExpect(status().isOk()).andExpect(jsonPath("$.passwordChangeRequired").value(true));
        mvc.perform(get("/api/reports/employees/export").header(HttpHeaders.AUTHORIZATION, temporary))
                .andExpect(status().isForbidden());
        changePassword(temporary, "temporary123", "changed123");
        mvc.perform(get("/api/reports/employees/export").header(HttpHeaders.AUTHORIZATION, temporary))
                .andExpect(status().isForbidden());

        String delegate = login("report-delegate", "changed123");
        mvc.perform(get("/api/users/me/access").header(HttpHeaders.AUTHORIZATION, delegate))
                .andExpect(status().isOk()).andExpect(jsonPath("$.modules[0]").value("Reports"));
        mvc.perform(get("/api/payrolls").header(HttpHeaders.AUTHORIZATION, delegate))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/documents").header(HttpHeaders.AUTHORIZATION, delegate))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/reports/employees/export").header(HttpHeaders.AUTHORIZATION, delegate))
                .andExpect(request().asyncStarted());

        mvc.perform(patch("/api/users/{id}/modules", id).header(HttpHeaders.AUTHORIZATION, admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"allowedModules\":\"Documents\"}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/reports/employees/export").header(HttpHeaders.AUTHORIZATION, delegate))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/documents").header(HttpHeaders.AUTHORIZATION, delegate))
                .andExpect(status().isOk());
        mvc.perform(patch("/api/users/{id}/status", id).header(HttpHeaders.AUTHORIZATION, admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":false}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/documents").header(HttpHeaders.AUTHORIZATION, delegate))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"report-delegate\",\"password\":\"changed123\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void employeeCanClockInAndSubmitLeaveForTheirOwnRecord() throws Exception {
        Employee employee = employee("self-service@example.test", "Self");
        Employee other = employee("other-service@example.test", "Other");
        String admin = login("admin", "admin123");
        var credentials = json.readTree(mvc.perform(post("/api/users/enable-employee/{id}", employee.getId())
                        .header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        String username = credentials.get("username").asText();
        String temporaryPassword = credentials.get("temporaryPassword").asText();
        changePassword(login(username, temporaryPassword), temporaryPassword, "employee123");
        String token = login(username, "employee123");

        mvc.perform(get("/api/employees/options").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(employee.getId()))
                .andExpect(jsonPath("$[0].salary").doesNotExist());
        mvc.perform(post("/api/attendances/clock-in/{id}", other.getId()).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isForbidden());
        long attendance = idOf(mvc.perform(post("/api/attendances/clock-in/{id}", employee.getId())
                .header(HttpHeaders.AUTHORIZATION, token)));
        mvc.perform(post("/api/attendances/clock-in/{id}", employee.getId()).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/attendances/clock-out/{id}", attendance).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.checkOut").isNotEmpty());

        long ownLeave = idOf(mvc.perform(post("/api/leaverequests").header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON).content(leave(employee.getId(), "APPROVED")))
                .andExpect(jsonPath("$.status").value("PENDING")));
        mvc.perform(put("/api/leaverequests/{id}", ownLeave).header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON).content(leave(employee.getId(), "APPROVED")))
                .andExpect(status().isForbidden());
        long otherLeave = idOf(mvc.perform(post("/api/leaverequests").header(HttpHeaders.AUTHORIZATION, admin)
                .contentType(MediaType.APPLICATION_JSON).content(leave(other.getId(), "PENDING"))));
        mvc.perform(get("/api/leaverequests/{id}", otherLeave).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/leaverequests").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void approvedLeaveCanBeUpdatedAndOverlappingLeaveReturnsConflict() throws Exception {
        Employee employee = employee("leave-review@example.test", "Leave");
        String admin = login("admin", "admin123");
        long approved = idOf(mvc.perform(post("/api/leaverequests").header(HttpHeaders.AUTHORIZATION, admin)
                .contentType(MediaType.APPLICATION_JSON).content(leave(employee.getId(), "APPROVED"))));
        mvc.perform(put("/api/leaverequests/{id}", approved).header(HttpHeaders.AUTHORIZATION, admin)
                .contentType(MediaType.APPLICATION_JSON).content(leave(employee.getId(), "APPROVED")))
                .andExpect(status().isOk());
        mvc.perform(post("/api/leaverequests").header(HttpHeaders.AUTHORIZATION, admin)
                .contentType(MediaType.APPLICATION_JSON).content(leave(employee.getId(), "APPROVED")))
                .andExpect(status().isConflict());
    }

    @Test
    void documentUploadAndDownloadUseStoredBytesAndDeletingRemovesTheFile() throws Exception {
        Employee employee = employee("document-workflow@example.test", "Document");
        String admin = login("admin", "admin123");
        byte[] bytes = "example employee document".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile file = new MockMultipartFile("file", "contract.txt", "text/plain", bytes);
        MockMultipartFile invalidMeta = new MockMultipartFile("meta", "", "text/plain", "{".getBytes(StandardCharsets.UTF_8));
        mvc.perform(multipart("/api/documents/upload").file(file).file(invalidMeta)
                .header(HttpHeaders.AUTHORIZATION, admin)).andExpect(status().isBadRequest());

        MockMultipartFile metadata = new MockMultipartFile("meta", "", "text/plain",
                ("{\"employee\":{\"id\":" + employee.getId() + "},\"docType\":\"Contract\"}").getBytes(StandardCharsets.UTF_8));
        long id = idOf(mvc.perform(multipart("/api/documents/upload").file(file).file(metadata)
                .header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(jsonPath("$.fileName").value("contract.txt"))
                .andExpect(jsonPath("$.filePath").doesNotExist())
                .andExpect(jsonPath("$.uploadedBy").doesNotExist()));
        try (var files = Files.list(documentsDirectory)) {
            assertThat(files.count()).isEqualTo(1);
        }
        mvc.perform(get("/api/documents/{id}/download", id))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/documents/{id}/download", id).header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isOk()).andExpect(content().bytes(bytes))
                .andExpect(header().exists(HttpHeaders.CONTENT_DISPOSITION));
        mvc.perform(delete("/api/documents/{id}", id).header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isNoContent());
        try (var files = Files.list(documentsDirectory)) {
            assertThat(files.count()).isZero();
        }
    }

    @Test
    void employeeCsvStreamsUtf8AndJwtFailuresReturnUnauthorized() throws Exception {
        Employee employee = employee("csv-workflow@example.test", "\u00c1lvaro");
        employee.setPhone("+91 123456");
        employees.save(employee);
        mvc.perform(get("/api/employees").header(HttpHeaders.AUTHORIZATION, "Bearer invalid"))
                .andExpect(status().isUnauthorized());

        String admin = login("admin", "admin123");
        mvc.perform(get("/api/employees").param("size", "0").header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isBadRequest());
        var started = mvc.perform(get("/api/reports/employees/export").header(HttpHeaders.AUTHORIZATION, admin)
                        .header(HttpHeaders.ORIGIN, "https://frontend.example.test"))
                .andExpect(request().asyncStarted()).andReturn();
        var response = mvc.perform(asyncDispatch(started)).andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, HttpHeaders.CONTENT_DISPOSITION))
                .andReturn().getResponse();
        assertThat(response.getContentAsString(StandardCharsets.UTF_8))
                .contains("\"First Name\"", "\"\u00c1lvaro\"", "\"'+91 123456\"");
    }

    private long idOf(ResultActions response) throws Exception {
        return json.readTree(response.andExpect(status().isOk()).andReturn().getResponse().getContentAsString())
                .get("id").asLong();
    }

    private String login(String username, String password) throws Exception {
        String body = "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}";
        var response = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andReturn().getResponse();
        return "Bearer " + json.readTree(response.getContentAsString()).get("token").asText();
    }

    private void changePassword(String token, String current, String replacement) throws Exception {
        mvc.perform(put("/api/users/me/password").header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"" + current + "\",\"newPassword\":\"" + replacement + "\"}"))
                .andExpect(status().isOk());
    }

    private Employee employee(String email, String firstName) {
        Employee employee = new Employee();
        employee.setFirstName(firstName);
        employee.setLastName("Test");
        employee.setEmail(email);
        employee.setSalary(50000.0);
        return employees.save(employee);
    }

    private String leave(long employeeId, String status) {
        return """
                {"employee":{"id":%d},"leaveType":"Vacation","startDate":"2027-03-01","endDate":"2027-03-05","status":"%s"}
                """.formatted(employeeId, status);
    }
}
