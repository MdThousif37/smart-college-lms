package edu.smartlms.library;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

@Service
public class LibraryService {

    private static final long MAX_FILE_SIZE = 20L * 1024 * 1024;

    private final LibraryRepository repository;
    private final Path uploadDirectory;

    public LibraryService(
            LibraryRepository repository,
            @Value("${library.upload-dir:library-uploads}") String uploadDirectory) {
        this.repository = repository;
        this.uploadDirectory = Path.of(uploadDirectory).toAbsolutePath().normalize();
    }

    public LibraryResource upload(
            MultipartFile file,
            String title,
            String description,
            String category,
            String author,
            String uploaderEmail) {

        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File is required");
        }

        if (file.getSize() > MAX_FILE_SIZE) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "PDF file exceeds the 20 MB upload limit");
        }

        String originalFilename = safeOriginalFilename(file.getOriginalFilename());
        if (!originalFilename.toLowerCase().endsWith(".pdf")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only PDF files are allowed");
        }

        String suppliedContentType = file.getContentType();
        if (suppliedContentType != null
                && !suppliedContentType.equalsIgnoreCase(LibraryResource.PDF_CONTENT_TYPE)
                && !suppliedContentType.equalsIgnoreCase("application/octet-stream")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only PDF files are allowed");
        }

        validatePdfContent(file);

        if (title == null || title.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Title is required");
        }

        String storedFilename;
        Path destination;
        try {
            Files.createDirectories(uploadDirectory);
            StoredFile storedFile = storePdf(file);
            storedFilename = storedFile.storedFilename();
            destination = storedFile.destination();
        } catch (ResponseStatusException ex) {
            throw ex;
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Unable to store PDF file");
        }

        try {
            LibraryResource resource = repository.saveAndFlush(new LibraryResource(
                    title.trim(),
                    blankToNull(description),
                    blankToNull(category),
                    blankToNull(author),
                    originalFilename,
                    storedFilename,
                    file.getSize(),
                    uploaderEmail
            ));
            return resource;
        } catch (DataIntegrityViolationException ex) {
            deleteStoredFile(destination);
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A library resource with this filename already exists");
        } catch (RuntimeException ex) {
            deleteStoredFile(destination);
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Unable to save PDF resource metadata");
        }
    }

    public java.util.List<LibraryResource> listAll() {
        return repository.findAllByOrderByUploadedAtDesc();
    }

    public java.util.List<LibraryResource> search(String query) {
        if (query == null || query.trim().isEmpty()) {
            return listAll();
        }
        return repository.searchByTitleOrAuthor(query.trim());
    }

    public java.util.List<LibraryResource> byCategory(String category) {
        if (category == null || category.trim().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Category is required");
        }
        return repository.findAllByCategoryIgnoreCaseOrderByUploadedAtDesc(category.trim());
    }

    public LibraryFile readPdf(Long id) {
        LibraryResource resource = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Library resource not found"));

        Path file = resolveStoredFile(resource);
        if (!Files.isRegularFile(file)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "PDF file not found");
        }

        try {
            byte[] bytes = Files.readAllBytes(file);
            return new LibraryFile(bytes, safeOriginalFilename(resource.getOriginalFilename()));
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Unable to read PDF file");
        }
    }

    public void delete(Long id) {
        LibraryResource resource = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Library resource not found"));

        Path file = resolveStoredFile(resource);
        try {
            Files.deleteIfExists(file);
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Unable to delete stored PDF file");
        }

        try {
            repository.delete(resource);
        } catch (RuntimeException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Unable to delete library resource metadata");
        }
    }

    public record LibraryFile(byte[] bytes, String originalFilename) {}

    private Path resolveStoredFile(LibraryResource resource) {
        String storedFilename = resource.getStoredFilename();
        if (storedFilename == null
                || storedFilename.contains("/")
                || storedFilename.contains("\\")
                || !storedFilename.endsWith(".pdf")) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Stored PDF filename is invalid");
        }

        String uuidValue = storedFilename.substring(0, storedFilename.length() - 4);
        try {
            UUID.fromString(uuidValue);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Stored PDF filename is invalid");
        }

        Path file = uploadDirectory.resolve(storedFilename).normalize();
        if (!file.getParent().equals(uploadDirectory)) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Stored PDF path is invalid");
        }
        return file;
    }

    private StoredFile storePdf(MultipartFile file) throws IOException {
        for (int attempt = 0; attempt < 10; attempt++) {
            String storedFilename = UUID.randomUUID().toString() + ".pdf";
            Path destination = uploadDirectory.resolve(storedFilename).normalize();
            if (!destination.getParent().equals(uploadDirectory)) {
                throw new IOException("Generated storage path escaped the upload directory");
            }

            try (InputStream input = file.getInputStream()) {
                Files.copy(input, destination);
                return new StoredFile(storedFilename, destination);
            } catch (FileAlreadyExistsException ex) {
                continue;
            }
        }
        throw new IOException("Unable to generate a unique stored filename");
    }

    private record StoredFile(String storedFilename, Path destination) {}

    private void validatePdfContent(MultipartFile file) {
        try (InputStream input = file.getInputStream();
             PDDocument document = PDDocument.load(input)) {
            document.getNumberOfPages();
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid PDF file");
        }
    }

    private String safeOriginalFilename(String filename) {
        if (filename == null || filename.isBlank()) {
            return "resource.pdf";
        }

        String value = filename.replace('\\', '/');
        int slashIndex = value.lastIndexOf('/');
        if (slashIndex >= 0) {
            value = value.substring(slashIndex + 1);
        }

        value = value.trim();
        if (value.isEmpty()) {
            return "resource.pdf";
        }
        return value.length() > 255 ? value.substring(value.length() - 255) : value;
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private void deleteStoredFile(Path destination) {
        try {
            Files.deleteIfExists(destination);
        } catch (IOException ignored) {
        }
    }
}
