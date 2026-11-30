
package edu.smartlms.lesson;

import edu.smartlms.course.Course;
import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "lessons")
public class Lesson {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "course_id", nullable = false)
    private Course course;

    @Column(nullable = false)
    private String title;

    @Column(length = 5000)
    private String content;

    private Integer lessonOrder;

    private LocalDateTime createdAt = LocalDateTime.now();

    protected Lesson() {}

    public Lesson(Course course, String title, String content, Integer lessonOrder) {
        this.course = course;
        this.title = title;
        this.content = content;
        this.lessonOrder = lessonOrder;
    }
    public Long getId() { return id; }
    public Course getCourse() { return course; }
    public String getTitle() { return title; }
    public String getContent() { return content; }
    public Integer getLessonOrder() { return lessonOrder; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
