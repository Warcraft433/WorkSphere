package com.worksphere.backend.controller;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.worksphere.backend.service.DocumentService;
import com.worksphere.backend.service.DocumentService.DocumentSummary;
import com.worksphere.backend.service.DocumentService.UploadMetadata;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/documents")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class DocumentController {
    private final DocumentService service;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @GetMapping
    public List<DocumentSummary> getAll() {
        return service.findAll();
    }

    @GetMapping("/{id}")
    public DocumentSummary getById(@PathVariable Long id) {
        return service.findById(id);
    }

    @GetMapping("/{id}/download")
    public ResponseEntity<Resource> download(@PathVariable Long id) {
        var download = service.download(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(download.fileName(), StandardCharsets.UTF_8).build().toString())
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(download.resource());
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public DocumentSummary upload(@RequestPart("file") MultipartFile file, @RequestPart("meta") String metaJson,
                                  Principal principal) throws IOException {
        UploadMetadata metadata;
        try {
            metadata = objectMapper.readValue(metaJson, UploadMetadata.class);
        } catch (JsonProcessingException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid document metadata.", e);
        }
        if (metadata == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Document metadata is required.");
        }
        return service.uploadDocument(file, metadata, principal.getName());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.deleteById(id);
    }
}
