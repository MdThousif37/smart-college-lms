package edu.smartlms.enrollment;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface EnrollmentRepository extends JpaRepository<Enrollment, Long> {
    List<Enrollment> findAllByUserEmailOrderByEnrolledAtDesc(String email);
    boolean existsByUserEmailAndCourseId(String email, Long courseId);

    @Modifying
    @Query("delete from Enrollment e where e.course.id = :courseId")
    int deleteAllByCourseId(@Param("courseId") Long courseId);
}
