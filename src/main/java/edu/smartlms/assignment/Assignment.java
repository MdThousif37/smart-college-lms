package edu.smartlms.assignment;
import jakarta.persistence.*;
import java.time.LocalDate;
@Entity
public class Assignment {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(nullable=false) private String title;
    @Column(length=2000) private String description;
    private String course;
    private LocalDate dueDate;
    private String createdBy;
    protected Assignment(){}
    public Assignment(String title,String description,String course,LocalDate dueDate,String createdBy){
        this.title=title;this.description=description;this.course=course;this.dueDate=dueDate;this.createdBy=createdBy;
    }
    public Long getId(){return id;} public String getTitle(){return title;}
    public String getDescription(){return description;} public String getCourse(){return course;}
    public LocalDate getDueDate(){return dueDate;} public String getCreatedBy(){return createdBy;}
}
