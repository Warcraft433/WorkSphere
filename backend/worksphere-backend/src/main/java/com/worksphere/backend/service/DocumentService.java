package com.worksphere.backend.service;

import com.worksphere.backend.entity.Document;
import com.worksphere.backend.entity.DocumentContent;
import com.worksphere.backend.dto.EmployeeName;
import com.worksphere.backend.entity.Employee;
import com.worksphere.backend.repository.DocumentRepository;
import com.worksphere.backend.repository.DocumentContentRepository;
import com.worksphere.backend.repository.EmployeeRepository;
import com.worksphere.backend.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.InvalidPathException;
import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
public class DocumentService {
    private final DocumentRepository repository;
    private final EmployeeRepository employeeRepository;
    private final UserRepository userRepository;
    private final DocumentContentRepository contentRepository;
    private final boolean storeInDatabase;
    private final Path uploadDir;

    public DocumentService(DocumentRepository repository, EmployeeRepository employeeRepository,
                           UserRepository userRepository, DocumentContentRepository contentRepository,
                           @Value("${worksphere.documents.directory:uploads}") String directory,
                           @Value("${worksphere.documents.store-in-database:false}") boolean storeInDatabase) {
        this.repository = repository;
        this.employeeRepository = employeeRepository;
        this.userRepository = userRepository;
        this.contentRepository = contentRepository;
        this.storeInDatabase = storeInDatabase;
        this.uploadDir = Path.of(directory).toAbsolutePath().normalize();
    }

    @Transactional(readOnly = true)
    public List<DocumentSummary> findAll() {
        return repository.findAll().stream().map(this::summary).toList();
    }

    @Transactional(readOnly = true)
    public DocumentSummary findById(Long id) {
        return summary(requireDocument(id));
    }

    @Transactional(rollbackFor = IOException.class)
    public DocumentSummary uploadDocument(MultipartFile file, UploadMetadata metadata, String username) throws IOException {
        if (metadata.employee() == null || metadata.employee().id() == null
                || metadata.docType() == null || metadata.docType().isBlank() || metadata.docType().length() > 50
                || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose an employee, document type, and a non-empty file.");
        }

        Employee employee = employeeRepository.findById(metadata.employee().id())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Employee not found."));
        String fileName = safeName(file.getOriginalFilename());
        if (fileName.isBlank() || fileName.length() > 255) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a file with a valid name of up to 255 characters.");
        }

        Document document = new Document();
        document.setEmployee(employee);
        document.setDocType(metadata.docType().trim());
        document.setFileName(fileName);
        document.setUploadedBy(userRepository.findByUsername(username));
        document.setUploadedOn(LocalDateTime.now());
        if (storeInDatabase) {
            Document saved = repository.save(document);
            contentRepository.save(new DocumentContent(saved, file.getBytes()));
            return summary(saved);
        }

        document.setFilePath(storeOnDisk(file));
        return summary(repository.save(document));
    }

    private String storeOnDisk(MultipartFile file) throws IOException {
        Files.createDirectories(uploadDir);
        Path target = Files.createTempFile(uploadDir, "document-", ".bin");
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) {
                    deleteFile(target);
                }
            }
        });
        try (InputStream stream = file.getInputStream()) {
            Files.copy(stream, target, StandardCopyOption.REPLACE_EXISTING);
        }
        return target.getFileName().toString();
    }

    @Transactional(readOnly = true)
    public DocumentDownload download(Long id) {
        Document document = requireDocument(id);
        if (document.getFilePath() == null) {
            DocumentContent content = contentRepository.findById(id)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "The document file is unavailable."));
            return new DocumentDownload(displayName(document), new ByteArrayResource(content.getFileBytes()));
        }
        Path path = storedPath(document.getFilePath());
        if (path == null || !Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "The document file is unavailable.");
        }
        return new DocumentDownload(displayName(document), new FileSystemResource(path));
    }

    @Transactional
    public void deleteById(Long id) {
        Document document = requireDocument(id);
        Path path = storedPath(document.getFilePath());
        if (document.getFilePath() == null) {
            contentRepository.deleteContent(id);
        }
        repository.delete(document);
        if (path != null) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    deleteFile(path);
                }
            });
        }
    }

    private Document requireDocument(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found."));
    }

    private Path storedPath(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            Path path = uploadDir.resolve(value).normalize();
            return uploadDir.equals(path.getParent()) ? path : null;
        } catch (InvalidPathException e) {
            return null;
        }
    }

    private void deleteFile(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException e) {
            log.warn("Could not remove stored document {}", path.getFileName(), e);
        }
    }

    private DocumentSummary summary(Document document) {
        return new DocumentSummary(document.getId(), EmployeeName.from(document.getEmployee()),
                document.getDocType(), displayName(document),
                document.getUploadedOn());
    }

    private String displayName(Document document) {
        return document.getFileName() == null ? safeName(document.getFilePath()) : document.getFileName();
    }

    private String safeName(String value) {
        if (value == null) {
            return "";
        }
        String name = value.replace('\\', '/');
        return name.substring(name.lastIndexOf('/') + 1).replaceAll("\\p{Cntrl}", "").trim();
    }

    public record EmployeeReference(Long id) {}
    public record UploadMetadata(EmployeeReference employee, String docType) {}
    public record DocumentSummary(Long id, EmployeeName employee, String docType, String fileName, LocalDateTime uploadedOn) {}
    public record DocumentDownload(String fileName, Resource resource) {}
}
