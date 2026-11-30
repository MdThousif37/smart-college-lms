package edu.smartlms.enrollment;

import edu.smartlms.course.CourseRepository;
import edu.smartlms.user.UserRepository;
import edu.smartlms.user.Role;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.transaction.annotation.Transactional;

@RestController
@RequestMapping("/api/enrollments")
public class EnrollmentController {
    private final EnrollmentRepository enrollments;
    private final CourseRepository courses;
    private final UserRepository users;
    public EnrollmentController(EnrollmentRepository enrollments, CourseRepository courses, UserRepository users) {
        this.enrollments = enrollments; this.courses = courses; this.users = users;
    }
    public record EnrollmentResponse(Long id, Long courseId, String title, String category, String instructor, LocalDateTime enrolledAt) {}

    @GetMapping("/me")
    @Transactional(readOnly = true)
    public List<EnrollmentResponse> mine(Authentication auth) {
        return enrollments.findAllByUserEmailOrderByEnrolledAtDesc(auth.getName()).stream().map(this::toResponse).toList();
    }
    private EnrollmentResponse toResponse(Enrollment e) {
        var c = e.getCourse();
        return new EnrollmentResponse(e.getId(), c.getId(), c.getTitle(), c.getCategory(), c.getInstructor(), e.getEnrolledAt());
    }
    @PostMapping("/courses/{courseId}")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public EnrollmentResponse enroll(@PathVariable Long courseId, Authentication auth) {
        var user = users.findByEmail(auth.getName()).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        if (user.getRole() != Role.STUDENT) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only student accounts can enrol in courses");
        var course = courses.findById(courseId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Course not found"));
        if (enrollments.existsByUserEmailAndCourseId(auth.getName(), courseId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You are already enrolled in this course");
        }
        return toResponse(enrollments.save(new Enrollment(user, course)));
    }
}
