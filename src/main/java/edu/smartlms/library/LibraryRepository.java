package edu.smartlms.library;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface LibraryRepository extends JpaRepository<LibraryResource, Long> {
    List<LibraryResource> findAllByOrderByUploadedAtDesc();

    @Query("""
            select r from LibraryResource r
            where lower(r.title) like lower(concat('%', :query, '%'))
               or lower(coalesce(r.author, '')) like lower(concat('%', :query, '%'))
               or lower(r.uploadedBy) like lower(concat('%', :query, '%'))
            order by r.uploadedAt desc
            """)
    List<LibraryResource> searchByTitleOrAuthor(@Param("query") String query);

    List<LibraryResource> findAllByCategoryIgnoreCaseOrderByUploadedAtDesc(String category);
}
