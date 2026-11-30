
package edu.smartlms.lesson;

import edu.smartlms.course.Course;
import edu.smartlms.course.CourseRepository;
import edu.smartlms.enrollment.EnrollmentRepository;
import edu.smartlms.user.AppUser;
import edu.smartlms.user.Role;
import edu.smartlms.user.UserRepository;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
public class LessonController {

    private final LessonRepository lessons;
    private final LessonProgressRepository progress;
    private final CourseRepository courses;
    private final EnrollmentRepository enrollments;
    private final UserRepository users;

    public LessonController(
            LessonRepository lessons,
            LessonProgressRepository progress,
            CourseRepository courses,
            EnrollmentRepository enrollments,
            UserRepository users) {

        this.lessons = lessons;
        this.progress = progress;
        this.courses = courses;
        this.enrollments = enrollments;
        this.users = users;
    }

    public record LessonRequest(
            @NotBlank String title,
            String content,
            Integer lessonOrder) {}

    public record LessonResponse(
            Long id,
            Long courseId,
            String title,
            String content,
            Integer lessonOrder,
            boolean completed) {}

    public record ProgressResponse(
            Long courseId,
            long totalLessons,
            long completedLessons,
            int percentage) {}

    private AppUser getUser(Authentication auth) {
        return users.findByEmail(auth.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "User not found"));
    }

    private void requireEnrollment(String email, Long courseId) {
        if (!enrollments.existsByUserEmailAndCourseId(email, courseId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Please enrol in this course first");
        }
    }

    private void requireStudent(AppUser user) {
        if (user.getRole() != Role.STUDENT) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Students only");
        }
    }

    private void requireTeacherOrAdmin(AppUser user) {
        if (user.getRole() != Role.TEACHER &&
                user.getRole() != Role.ADMIN) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only teachers and admins can add lessons");
        }
    }

    @PostMapping("/api/courses/{courseId}/lessons")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Lesson addLesson(
            @PathVariable Long courseId,
            @Valid @RequestBody LessonRequest request,
            Authentication auth) {

        AppUser user = getUser(auth);
        requireTeacherOrAdmin(user);

        Course course = courses.findById(courseId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Course not found"));

        int order = request.lessonOrder() != null
                ? request.lessonOrder()
                : (int) lessons.countByCourseId(courseId) + 1;

        return lessons.save(new Lesson(
                course,
                request.title(),
                request.content(),
                order
        ));
    }

    @DeleteMapping("/api/lessons/{lessonId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void deleteLesson(
            @PathVariable Long lessonId,
            Authentication auth) {

        AppUser user = getUser(auth);
        requireTeacherOrAdmin(user);

        Lesson lesson = lessons.findById(lessonId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Lesson not found"));

        progress.deleteAllByLessonId(lessonId);
        lessons.delete(lesson);
    }

    @GetMapping("/api/courses/{courseId}/lessons")
    @Transactional(readOnly = true)
    public List<LessonResponse> getLessons(
            @PathVariable Long courseId,
            Authentication auth) {

        AppUser user = getUser(auth);

        courses.findById(courseId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Course not found"));

        boolean student = user.getRole() == Role.STUDENT;

        if (student) {
            requireEnrollment(user.getEmail(), courseId);
        } else if (user.getRole() != Role.TEACHER &&
                user.getRole() != Role.ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }

        var completedIds = progress
                .findAllByUserEmailAndLessonCourseId(
                        user.getEmail(), courseId)
                .stream()
                .filter(LessonProgress::isCompleted)
                .map(p -> p.getLesson().getId())
                .collect(java.util.stream.Collectors.toSet());

        return lessons.findAllByCourseIdOrderByLessonOrderAsc(courseId)
                .stream()
                .map(l -> new LessonResponse(
                        l.getId(),
                        courseId,
                        l.getTitle(),
                        l.getContent(),
                        l.getLessonOrder(),
                        completedIds.contains(l.getId())
                ))
                .toList();
    }

    @PostMapping("/api/lessons/{lessonId}/complete")
    @Transactional
    public ProgressResponse completeLesson(
            @PathVariable Long lessonId,
            Authentication auth) {

        AppUser user = getUser(auth);
        requireStudent(user);

        Lesson lesson = lessons.findById(lessonId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Lesson not found"));

        Long courseId = lesson.getCourse().getId();

        requireEnrollment(user.getEmail(), courseId);

        var existing = progress.findByUserEmailAndLessonId(
                user.getEmail(), lessonId);

        if (existing.isEmpty()) {
            progress.save(new LessonProgress(user, lesson));
        }

        return getProgress(courseId, user.getEmail());
    }

    @GetMapping("/api/courses/{courseId}/progress")
    @Transactional(readOnly = true)
    public ProgressResponse courseProgress(
            @PathVariable Long courseId,
            Authentication auth) {

        AppUser user = getUser(auth);
        requireStudent(user);
        requireEnrollment(user.getEmail(), courseId);

        return getProgress(courseId, user.getEmail());
    }

    private ProgressResponse getProgress(Long courseId, String email) {

        long total = lessons.countByCourseId(courseId);

        long completed = progress
                .countByUserEmailAndLessonCourseIdAndCompletedTrue(
                        email, courseId);

        int percentage = total == 0
                ? 0
                : (int) Math.round(completed * 100.0 / total);

        return new ProgressResponse(
                courseId, total, completed, percentage);
    }
}
