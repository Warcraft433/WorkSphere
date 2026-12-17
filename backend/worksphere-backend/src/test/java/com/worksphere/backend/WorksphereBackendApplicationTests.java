package com.worksphere.backend;

import com.worksphere.backend.config.DataSeeder;
import com.worksphere.backend.repository.DepartmentRepository;
import com.worksphere.backend.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "worksphere.isolated-demo=true")
@org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
class WorksphereBackendApplicationTests {
    @Test
    void demoSessionOnlyServesSamples(@Autowired MockMvc mvc) throws Exception {
        var login = mvc.perform(post("/api/auth/login").contentType("application/json")
                .content("""
                        {"username":"admin","password":"admin123"}
                        """)).andExpect(status().isOk()).andReturn().getResponse();
        String bearer = "Bearer " + new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(login.getContentAsString()).get("token").asText();
        mvc.perform(get("/api/dashboard/stats").header("Authorization", bearer))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalEmployees").value(2));
        mvc.perform(get("/api/users").header("Authorization", bearer)).andExpect(status().isForbidden());
        mvc.perform(delete("/api/users/1").header("Authorization", bearer)).andExpect(status().isForbidden());
    }

    @Test
    void protectsAdminAndRestoresDepartment(@Autowired DataSeeder seed, @Autowired UserService service,
            @Autowired DepartmentRepository departments) {
        var admin = service.findAll().stream().filter(u -> u.getUsername().equals("admin")).findFirst().orElseThrow();
        assertThrows(IllegalArgumentException.class, () -> service.toggleStatus(admin.getId(), false));
        assertThrows(IllegalArgumentException.class, () -> service.deleteById(admin.getId()));
        assertThrows(IllegalArgumentException.class, () -> service.changePassword("admin", "admin123", "changed"));
        departments.delete(departments.findAll().getFirst());
        seed.run();
        seed.run();
        assertEquals(5, departments.count());
        assertEquals(admin.getPassword(), service.findById(admin.getId()).getPassword());
    }


	@Test
	void contextLoads() {
	}

}
