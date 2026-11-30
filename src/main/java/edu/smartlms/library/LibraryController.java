package edu.smartlms.library;

import org.springframework.http.HttpStatus;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/library")
public class LibraryController {

    private final LibraryService libraryService;

    public LibraryController(LibraryService libraryService) {
        this.libraryService = libraryService;
    }

    public record UploadResponse(
            Long id,
            String title,
            String description,
            String category,
            String author,
            String originalFilename,
            String contentType,
            long fileSize,
            String uploadedBy,
            LocalDateTime uploadedAt) {}

    public record ResourceResponse(
            Long id,
            String title,
            String description,
            String category,
            String author,
            String originalFilename,
            String contentType,
            long fileSize,
            String uploadedBy,
            LocalDateTime uploadedAt) {}

    @PostMapping(value = "/upload", consumes = "multipart/form-data")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public UploadResponse upload(
            @RequestParam("file") MultipartFile file,
            @RequestParam("title") String title,
            @RequestParam(required = false) String description,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String author,
            Authentication authentication) {

        LibraryResource resource = libraryService.upload(
                file,
                title,
                description,
                category,
                author,
                authentication.getName()
        );

        return new UploadResponse(
                resource.getId(),
                resource.getTitle(),
                resource.getDescription(),
                resource.getCategory(),
                resource.getAuthor(),
                resource.getOriginalFilename(),
                resource.getContentType(),
                resource.getFileSize(),
                resource.getUploadedBy(),
                resource.getUploadedAt()
        );
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('STUDENT','TEACHER','ADMIN')")
    public List<ResourceResponse> all() {
        return libraryService.listAll().stream().map(this::toResponse).toList();
    }

    @GetMapping("/search")
    @PreAuthorize("hasAnyRole('STUDENT','TEACHER','ADMIN')")
    public List<ResourceResponse> search(@RequestParam(required = false) String q) {
        return libraryService.search(q).stream().map(this::toResponse).toList();
    }

    @GetMapping("/category/{category}")
    @PreAuthorize("hasAnyRole('STUDENT','TEACHER','ADMIN')")
    public List<ResourceResponse> byCategory(@PathVariable String category) {
        return libraryService.byCategory(category).stream().map(this::toResponse).toList();
    }

    @GetMapping("/{id}/view")
    @PreAuthorize("hasAnyRole('STUDENT','TEACHER','ADMIN')")
    public ResponseEntity<Resource> view(@PathVariable Long id) {
        return pdfResponse(id, true);
    }

    @GetMapping("/{id}/download")
    @PreAuthorize("hasAnyRole('STUDENT','TEACHER','ADMIN')")
    public ResponseEntity<Resource> download(@PathVariable Long id) {
        return pdfResponse(id, false);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        libraryService.delete(id);
    }

    private ResponseEntity<Resource> pdfResponse(Long id, boolean inline) {
        LibraryService.LibraryFile file = libraryService.readPdf(id);
        ByteArrayResource resource = new ByteArrayResource(file.bytes());

        String safeName = file.originalFilename()
                .replace('\\', '_')
                .replace('/', '_')
                .replace('\r', '_')
                .replace('\n', '_')
                .replace('"', '_');

        ContentDisposition disposition = (inline
                ? ContentDisposition.inline()
                : ContentDisposition.attachment())
                .filename(safeName)
                .build();

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentLength(file.bytes().length)
                .body(resource);
    }

    private ResourceResponse toResponse(LibraryResource resource) {
        return new ResourceResponse(
                resource.getId(),
                resource.getTitle(),
                resource.getDescription(),
                resource.getCategory(),
                resource.getAuthor(),
                resource.getOriginalFilename(),
                resource.getContentType(),
                resource.getFileSize(),
                resource.getUploadedBy(),
                resource.getUploadedAt()
        );
    }
}
