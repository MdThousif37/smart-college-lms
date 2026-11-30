package edu.smartlms.course;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
public class Course {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(nullable=false) private String title;
    @Column(length=1200) private String description;
    private String instructor;
    private String category;
    private String color = "violet";
    private LocalDateTime createdAt = LocalDateTime.now();
    protected Course() {}
    public Course(String title, String description, String instructor, String category, String color) {
        this.title=title; this.description=description; this.instructor=instructor;
        this.category=category; this.color=color;
    }
    public Long getId(){return id;} public String getTitle(){return title;}
    public String getDescription(){return description;} public String getInstructor(){return instructor;}
    public String getCategory(){return category;} public String getColor(){return color;}
}
