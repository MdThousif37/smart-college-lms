package edu.smartlms.announcement;
import jakarta.persistence.*;
import java.time.LocalDateTime;
@Entity
public class Announcement {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(nullable=false) private String title;
    @Column(nullable=false,length=2000) private String message;
    private String audience = "ALL";
    private String author;
    private LocalDateTime createdAt = LocalDateTime.now();
    protected Announcement(){}
    public Announcement(String title,String message,String audience,String author){
        this.title=title;this.message=message;this.audience=audience;this.author=author;
    }
    public Long getId(){return id;} public String getTitle(){return title;}
    public String getMessage(){return message;} public String getAudience(){return audience;}
    public String getAuthor(){return author;} public LocalDateTime getCreatedAt(){return createdAt;}
}
