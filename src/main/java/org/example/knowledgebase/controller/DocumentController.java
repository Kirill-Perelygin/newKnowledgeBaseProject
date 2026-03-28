package org.example.knowledgebase.controller;

import org.example.knowledgebase.dto.*;
import org.example.knowledgebase.service.DocumentService;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api/v1")
public class DocumentController {

    private final DocumentService documentService;

    public DocumentController(DocumentService documentService) {
        this.documentService = documentService;
    }

    @PostMapping("/create")
    public ResponseEntity<ApiEnvelope<CreateDocumentResponse>> createDocument(
            @RequestParam("folderId") String folderId,
            @RequestParam("fileGuid") String fileGuid,
            @RequestParam("file") MultipartFile file,
            Authentication authentication) {
        CreateDocumentResponse body = documentService.createDocument(
                folderId,
                fileGuid,
                file,
                authentication.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(new ApiEnvelope<>(body));
    }

    @GetMapping("/download")
    public ResponseEntity<InputStreamResource> downloadDocument(@RequestParam("fileGuid") String fileGuid) {
        DownloadPayload payload = documentService.loadForDownload(fileGuid);
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(payload.fileName(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentType(MediaType.parseMediaType(payload.contentType()))
                .body(new InputStreamResource(payload.stream()));
    }

    @PostMapping("/delete")
    public ResponseEntity<ApiEnvelope<DeleteResponse>> deleteDocument(
            @RequestParam("fileGuid") String fileGuid,
            Authentication authentication) {
        DeleteResponse body = documentService.deleteDocument(fileGuid, authentication.getName());
        return ResponseEntity.ok(new ApiEnvelope<>(body));
    }

    @PostMapping("/move")
    public ResponseEntity<ApiEnvelope<MoveResponse>> moveDocument(
            @RequestParam("fileGuid") String fileGuid,
            @RequestParam("newFolderId") String newFolderId,
            Authentication authentication) {
        MoveResponse body = documentService.moveDocument(fileGuid, newFolderId, authentication.getName());
        return ResponseEntity.ok(new ApiEnvelope<>(body));
    }

    @GetMapping("/me")
    public ResponseEntity<ApiEnvelope<UserInfoResponse>> me(Authentication authentication) {
        boolean admin = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch("ROLE_ADMIN"::equals);
        return ResponseEntity.ok(new ApiEnvelope<>(new UserInfoResponse(authentication.getName(), admin)));
    }

    @GetMapping("/folders")
    public ResponseEntity<ApiEnvelope<FoldersListResponse>> getFolders() {
        return ResponseEntity.ok(new ApiEnvelope<>(documentService.getFolders()));
    }

    @GetMapping("/documents")
    public ResponseEntity<ApiEnvelope<DocumentsListResponse>> getDocuments(
            @RequestParam("folderId") String folderId) {
        return ResponseEntity.ok(new ApiEnvelope<>(documentService.getDocuments(folderId)));
    }
}
