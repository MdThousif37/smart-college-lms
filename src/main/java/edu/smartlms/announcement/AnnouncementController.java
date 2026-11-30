package edu.smartlms.announcement;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
@RestController
@RequestMapping("/api/announcements")
public class AnnouncementController {
    private final AnnouncementRepository repo;
    public AnnouncementController(AnnouncementRepository repo){this.repo=repo;}
    public record Request(@NotBlank String title,@NotBlank String message,String audience){}
    @GetMapping public List<Announcement> all(){return repo.findAll().stream()
            .sorted((a,b)->b.getCreatedAt().compareTo(a.getCreatedAt())).toList();}
    @PostMapping @PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
    public Announcement create(@Valid @RequestBody Request r, Authentication auth){
        String audience=(r.audience()==null||r.audience().isBlank())?"ALL":r.audience();
        return repo.save(new Announcement(r.title(),r.message(),audience,auth.getName()));
    }
}
