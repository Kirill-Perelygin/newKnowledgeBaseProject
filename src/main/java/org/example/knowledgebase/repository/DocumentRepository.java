package org.example.knowledgebase.repository;

import org.example.knowledgebase.model.Document;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DocumentRepository extends JpaRepository<Document, String> {
    Optional<Document> findByFileGuidAndTimeDeletedIsNull(String fileGuid);

    @Query("SELECT d FROM Document d WHERE d.folderId = :folderId AND d.timeDeleted IS NULL ORDER BY d.createdAt DESC")
    List<Document> findActiveByFolderId(@Param("folderId") String folderId);
    boolean existsByFolderIdAndFileNameAndTimeDeletedIsNull(String folderId, String fileName);
    long countByFolderIdAndTimeDeletedIsNull(String folderId);
}

