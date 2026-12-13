package com.worksphere.backend.service;

import com.opencsv.CSVWriter;
import com.worksphere.backend.entity.Employee;
import com.worksphere.backend.repository.EmployeeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ReportService {
    private static final int BATCH_SIZE = 500;
    private final EmployeeRepository employeeRepository;

    public void writeEmployeeCsv(OutputStream output) throws IOException {
        try (CSVWriter writer = new CSVWriter(new OutputStreamWriter(output, StandardCharsets.UTF_8))) {
            writer.writeNext(new String[]{"ID", "First Name", "Last Name", "Email", "Phone", "Hire Date", "Salary"});

            long lastId = 0;
            List<Employee> batch;
            do {
                batch = employeeRepository.findByIdGreaterThanOrderByIdAsc(lastId, PageRequest.of(0, BATCH_SIZE));
                for (Employee employee : batch) {
                    writer.writeNext(new String[]{
                            employee.getId().toString(),
                            spreadsheetText(employee.getFirstName()),
                            spreadsheetText(employee.getLastName()),
                            spreadsheetText(employee.getEmail()),
                            spreadsheetText(employee.getPhone()),
                            employee.getHireDate() == null ? "" : employee.getHireDate().toString(),
                            employee.getSalary() == null ? "" : employee.getSalary().toString()
                    });
                    lastId = employee.getId();
                }
                writer.flush();
                if (writer.checkError()) {
                    throw new IOException("Could not write employee CSV.", writer.getException());
                }
            } while (batch.size() == BATCH_SIZE);
        }
    }

    private String spreadsheetText(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        String trimmed = value.stripLeading();
        if ("\t\r\n".indexOf(value.charAt(0)) >= 0
                || (!trimmed.isEmpty() && "=+-@".indexOf(trimmed.charAt(0)) >= 0)) {
            return "'" + value;
        }
        return value;
    }
}
