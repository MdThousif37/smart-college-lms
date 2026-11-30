package edu.smartlms.lesson;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface LessonRepository extends JpaRepository<Lesson, Long> {

    List<Lesson> findAllByCourseIdOrderByLessonOrderAsc(Long courseId);
    long countByCourseId(Long courseId);

    @Modifying
    @Query("delete from Lesson l where l.course.id = :courseId")
    int deleteAllByCourseId(@Param("courseId") Long courseId);
}
