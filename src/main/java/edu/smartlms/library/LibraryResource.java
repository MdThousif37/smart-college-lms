package edu.smartlms.library;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "library_resources")
public class LibraryResource {

    public static final String PDF_CONTENT_TYPE = "application/pdf";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(length = 2000)
    private String description;

    private String category;

    private String author;

    @Column(nullable = false)
    private String originalFilename;

    @Column(nullable = false, unique = true)
    private String storedFilename;

    @Column(nullable = false)
    private String contentType = PDF_CONTENT_TYPE;

    @Column(nullable = false)
    private long fileSize;

    @Column(nullable = false)
    private String uploadedBy;

    @Column(nullable = false)
    private LocalDateTime uploadedAt = LocalDateTime.now();

    protected LibraryResource() {}

    public LibraryResource(
            String title,
            String description,
            String category,
            String author,
            String originalFilename,
            String storedFilename,
            long fileSize,
            String uploadedBy) {
        this.title = title;
        this.description = description;
        this.category = category;
        this.author = author;
        this.originalFilename = originalFilename;
        this.storedFilename = storedFilename;
        this.contentType = PDF_CONTENT_TYPE;
        this.fileSize = fileSize;
        this.uploadedBy = uploadedBy;
    }

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public String getCategory() { return category; }
    public String getAuthor() { return author; }
    public String getOriginalFilename() { return originalFilename; }
    public String getStoredFilename() { return storedFilename; }
    public String getContentType() { return contentType; }
    public long getFileSize() { return fileSize; }
    public String getUploadedBy() { return uploadedBy; }
    public LocalDateTime getUploadedAt() { return uploadedAt; }
}
