package com.worksphere.backend;

import com.worksphere.backend.config.DataSeeder;
import com.worksphere.backend.repository.DepartmentRepository;
import com.worksphere.backend.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class WorksphereBackendApplicationTests {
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
