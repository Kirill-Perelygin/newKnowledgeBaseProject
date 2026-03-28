package org.example.knowledgebase.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "documents")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Document {
    @Id
    @Column(name = "file_guid", nullable = false, unique = true)
    private String fileGuid;

    @Column(name = "file_name", nullable = false)
    private String fileName;

    @Column(name = "folder_id", nullable = false)
    private String folderId;

    @Column(name = "storage_key", nullable = false)
    private String storageKey;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "created_by", nullable = false)
    private String createdBy;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "updated_by", nullable = false)
    private String updatedBy;

    @Column(name = "time_deleted")
    private Instant timeDeleted;

    @Column(name = "deleted_by")
    private String deletedBy;
}

