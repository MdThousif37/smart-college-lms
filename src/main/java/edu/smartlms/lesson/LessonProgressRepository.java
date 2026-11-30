
package edu.smartlms.lesson;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface LessonProgressRepository
        extends JpaRepository<LessonProgress, Long> {

    List<LessonProgress> findAllByUserEmailAndLessonCourseId(
            String email, Long courseId
    );

    Optional<LessonProgress> findByUserEmailAndLessonId(
            String email, Long lessonId
    );

    long countByUserEmailAndLessonCourseIdAndCompletedTrue(
            String email, Long courseId
    );

    @Modifying
    @Query("delete from LessonProgress p where p.lesson.id = :lessonId")
    int deleteAllByLessonId(@Param("lessonId") Long lessonId);

    @Modifying
    @Query("""
            delete from LessonProgress p
            where p.lesson.id in (
                select l.id from Lesson l where l.course.id = :courseId
            )
            """)
    int deleteAllByCourseId(@Param("courseId") Long courseId);
}
