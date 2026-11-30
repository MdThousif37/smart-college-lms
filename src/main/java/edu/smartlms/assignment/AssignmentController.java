package edu.smartlms.assignment;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.time.LocalDate;
import java.util.List;
@RestController
@RequestMapping("/api/assignments")
public class AssignmentController {
    private final AssignmentRepository repo;
    public AssignmentController(AssignmentRepository repo){this.repo=repo;}
    public record Request(@NotBlank String title,String description,String course,LocalDate dueDate){}
    @GetMapping public List<Assignment> all(){return repo.findAll();}
    @PostMapping @PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
    public Assignment create(@Valid @RequestBody Request r,Authentication auth){
        return repo.save(new Assignment(r.title(),r.description(),r.course(),r.dueDate(),auth.getName()));
    }
}
