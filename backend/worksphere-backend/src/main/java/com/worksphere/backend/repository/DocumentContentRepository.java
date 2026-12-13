package com.worksphere.backend.repository;

import com.worksphere.backend.entity.DocumentContent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DocumentContentRepository extends JpaRepository<DocumentContent, Long> {
    @Modifying
    @Query("delete from DocumentContent content where content.id = :documentId")
    void deleteContent(@Param("documentId") Long documentId);
}
