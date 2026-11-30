package edu.smartlms.course;

import edu.smartlms.enrollment.EnrollmentRepository;
import edu.smartlms.lesson.LessonProgressRepository;
import edu.smartlms.lesson.LessonRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/courses")
public class CourseController {
    private final CourseRepository courses;
    private final LessonProgressRepository progress;
    private final LessonRepository lessons;
    private final EnrollmentRepository enrollments;

    public CourseController(
            CourseRepository courses,
            LessonProgressRepository progress,
            LessonRepository lessons,
            EnrollmentRepository enrollments) {
        this.courses = courses;
        this.progress = progress;
        this.lessons = lessons;
        this.enrollments = enrollments;
    }

    public record CourseRequest(@NotBlank String title, String description, String instructor,
                                String category, String color) {}

    @GetMapping
    public List<Course> all() {
        return courses.findAll();
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
    public Course create(@Valid @RequestBody CourseRequest request) {
        return courses.save(new Course(
                request.title(),
                request.description(),
                request.instructor(),
                request.category(),
                request.color()
        ));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
    @Transactional
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        Course course = courses.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Course not found"));

        progress.deleteAllByCourseId(id);
        lessons.deleteAllByCourseId(id);
        enrollments.deleteAllByCourseId(id);
        courses.delete(course);
    }
}
