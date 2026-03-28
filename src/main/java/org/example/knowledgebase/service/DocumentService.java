package org.example.knowledgebase.service;

import org.example.knowledgebase.dto.*;
import org.example.knowledgebase.exception.KnowledgeBaseException;
import org.example.knowledgebase.model.Document;
import org.example.knowledgebase.model.Folder;
import org.example.knowledgebase.repository.DocumentRepository;
import org.example.knowledgebase.storage.FileStorageService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class DocumentService {
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("docx", "pdf");
    private static final DateTimeFormatter ISO_INSTANT = DateTimeFormatter.ISO_INSTANT;

    private final DocumentRepository documentRepository;
    private final FileStorageService fileStorageService;

    public DocumentService(DocumentRepository documentRepository, FileStorageService fileStorageService) {
        this.documentRepository = documentRepository;
        this.fileStorageService = fileStorageService;
    }

    @Transactional
    public CreateDocumentResponse createDocument(String folderId, String fileGuid, MultipartFile file, String userId) {
        Folder folder = Folder.fromId(folderId)
                .orElseThrow(() -> new KnowledgeBaseException(
                        "INVALID_FOLDER_ID",
                        "Недопустимый идентификатор папки",
                        HttpStatus.BAD_REQUEST));

        if (!StringUtils.hasText(fileGuid)) {
            throw new KnowledgeBaseException(
                    "INTERNAL_ERROR",
                    "Параметр fileGuid обязателен",
                    HttpStatus.BAD_REQUEST);
        }

        if (documentRepository.existsById(fileGuid.trim())) {
            throw new KnowledgeBaseException(
                    "FILE_GUID_ALREADY_EXISTS",
                    "Документ с таким fileGuid уже существует",
                    HttpStatus.CONFLICT);
        }

        if (file == null || file.isEmpty()) {
            throw new KnowledgeBaseException(
                    "INTERNAL_ERROR",
                    "Файл не передан или пуст",
                    HttpStatus.BAD_REQUEST);
        }

        String fileName = file.getOriginalFilename();
        if (!StringUtils.hasText(fileName)) {
            throw new KnowledgeBaseException(
                    "INTERNAL_ERROR",
                    "Не удалось определить имя файла",
                    HttpStatus.BAD_REQUEST);
        }

        String extension = extensionOf(fileName);
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new KnowledgeBaseException(
                    "INVALID_FILE_FORMAT",
                    "Допустимы только файлы форматов docx и pdf",
                    HttpStatus.BAD_REQUEST);
        }

        if (documentRepository.existsByFolderIdAndFileNameAndTimeDeletedIsNull(folder.getId(), fileName)) {
            throw new KnowledgeBaseException(
                    "FILE_ALREADY_EXISTS",
                    "В выбранной папке уже существует активный файл с таким именем",
                    HttpStatus.CONFLICT);
        }

        String storageKey = fileGuid.trim();
        try {
            fileStorageService.saveFile(storageKey, file);
        } catch (RuntimeException e) {
            throw new KnowledgeBaseException(
                    "STORAGE_ERROR",
                    "Ошибка записи во внешнее хранилище",
                    HttpStatus.INTERNAL_SERVER_ERROR);
        }

        Instant now = Instant.now();
        Document entity = Document.builder()
                .fileGuid(fileGuid.trim())
                .fileName(fileName)
                .folderId(folder.getId())
                .storageKey(storageKey)
                .createdAt(now)
                .createdBy(userId)
                .updatedAt(now)
                .updatedBy(userId)
                .timeDeleted(null)
                .deletedBy(null)
                .build();

        try {
            documentRepository.save(entity);
        } catch (RuntimeException e) {
            try {
                fileStorageService.deleteFile(storageKey);
            } catch (RuntimeException ignored) {
                // best-effort cleanup
            }
            throw new KnowledgeBaseException(
                    "INTERNAL_ERROR",
                    "Ошибка записи в базу данных",
                    HttpStatus.INTERNAL_SERVER_ERROR);
        }

        return new CreateDocumentResponse(entity.getFileGuid(), entity.getFileName(), entity.getFolderId());
    }

    public DownloadPayload loadForDownload(String fileGuid) {
        if (!StringUtils.hasText(fileGuid)) {
            throw new KnowledgeBaseException(
                    "INTERNAL_ERROR",
                    "Параметр fileGuid обязателен",
                    HttpStatus.BAD_REQUEST);
        }

        Document doc = documentRepository.findById(fileGuid.trim())
                .orElseThrow(() -> new KnowledgeBaseException(
                        "FILE_NOT_FOUND",
                        "Документ не найден",
                        HttpStatus.NOT_FOUND));

        if (doc.getTimeDeleted() != null) {
            throw new KnowledgeBaseException(
                    "FILE_NOT_FOUND",
                    "Документ не найден или был удалён",
                    HttpStatus.NOT_FOUND);
        }

        try {
            return new DownloadPayload(
                    doc.getFileName(),
                    contentTypeForExtension(extensionOf(doc.getFileName())),
                    fileStorageService.getFile(doc.getStorageKey()));
        } catch (RuntimeException e) {
            throw new KnowledgeBaseException(
                    "STORAGE_ERROR",
                    "Файл недоступен во внешнем хранилище",
                    HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Transactional
    public DeleteResponse deleteDocument(String fileGuid, String userId) {
        if (!StringUtils.hasText(fileGuid)) {
            throw new KnowledgeBaseException(
                    "INTERNAL_ERROR",
                    "Параметр fileGuid обязателен",
                    HttpStatus.BAD_REQUEST);
        }

        Document doc = documentRepository.findById(fileGuid.trim())
                .orElseThrow(() -> new KnowledgeBaseException(
                        "FILE_NOT_FOUND",
                        "Документ не найден",
                        HttpStatus.NOT_FOUND));

        if (doc.getTimeDeleted() != null) {
            throw new KnowledgeBaseException(
                    "FILE_ALREADY_DELETED",
                    "Документ уже был удалён",
                    HttpStatus.CONFLICT);
        }

        try {
            fileStorageService.deleteFile(doc.getStorageKey());
        } catch (RuntimeException e) {
            throw new KnowledgeBaseException(
                    "STORAGE_ERROR",
                    "Ошибка удаления из внешнего хранилища",
                    HttpStatus.INTERNAL_SERVER_ERROR);
        }

        Instant now = Instant.now();
        doc.setTimeDeleted(now);
        doc.setDeletedBy(userId);
        doc.setUpdatedAt(now);
        doc.setUpdatedBy(userId);
        documentRepository.save(doc);

        return new DeleteResponse(doc.getFileGuid(), true);
    }

    @Transactional
    public MoveResponse moveDocument(String fileGuid, String newFolderId, String userId) {
        if (!StringUtils.hasText(fileGuid)) {
            throw new KnowledgeBaseException(
                    "INTERNAL_ERROR",
                    "Параметр fileGuid обязателен",
                    HttpStatus.BAD_REQUEST);
        }

        Document doc = documentRepository.findById(fileGuid.trim())
                .orElseThrow(() -> new KnowledgeBaseException(
                        "FILE_NOT_FOUND",
                        "Документ не найден",
                        HttpStatus.NOT_FOUND));

        if (doc.getTimeDeleted() != null) {
            throw new KnowledgeBaseException(
                    "FILE_ALREADY_DELETED",
                    "Нельзя переместить удалённый документ",
                    HttpStatus.CONFLICT);
        }

        Folder target = Folder.fromId(newFolderId)
                .orElseThrow(() -> new KnowledgeBaseException(
                        "INVALID_FOLDER_ID",
                        "Недопустимый идентификатор целевой папки",
                        HttpStatus.BAD_REQUEST));

        if (doc.getFolderId().equals(target.getId())) {
            throw new KnowledgeBaseException(
                    "MOVE_TO_SAME_FOLDER",
                    "Документ уже находится в этой папке",
                    HttpStatus.CONFLICT);
        }

        if (documentRepository.existsByFolderIdAndFileNameAndTimeDeletedIsNull(target.getId(), doc.getFileName())) {
            throw new KnowledgeBaseException(
                    "FILE_ALREADY_EXISTS",
                    "В целевой папке уже есть активный файл с таким именем",
                    HttpStatus.CONFLICT);
        }

        Instant now = Instant.now();
        doc.setFolderId(target.getId());
        doc.setUpdatedAt(now);
        doc.setUpdatedBy(userId);
        documentRepository.save(doc);

        return new MoveResponse(doc.getFileGuid(), doc.getFolderId());
    }

    public FoldersListResponse getFolders() {
        var folders = Arrays.stream(Folder.values())
                .sorted(Comparator.comparing(Folder::ordinal))
                .map(f -> new FolderResponse(
                        f.getId(),
                        f.getName(),
                        documentRepository.countByFolderIdAndTimeDeletedIsNull(f.getId())))
                .collect(Collectors.toList());
        return new FoldersListResponse(folders);
    }

    @Transactional(readOnly = true)
    public DocumentsListResponse getDocuments(String folderId) {
        Folder.fromId(folderId)
                .orElseThrow(() -> new KnowledgeBaseException(
                        "INVALID_FOLDER_ID",
                        "Недопустимый идентификатор папки",
                        HttpStatus.BAD_REQUEST));

        var docs = documentRepository.findActiveByFolderId(folderId).stream()
                .map(d -> new DocumentResponse(
                        d.getFileGuid(),
                        d.getFileName(),
                        d.getFolderId(),
                        formatCreatedAt(d.getCreatedAt())))
                .collect(Collectors.toList());
        return new DocumentsListResponse(docs);
    }

    private static String formatCreatedAt(Instant createdAt) {
        return createdAt == null ? "" : ISO_INSTANT.format(createdAt);
    }

    private static String extensionOf(String fileName) {
        int dot = fileName.lastIndexOf('.');
        if (dot < 0 || dot == fileName.length() - 1) {
            return "";
        }
        return fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private static String contentTypeForExtension(String ext) {
        return switch (ext) {
            case "pdf" -> "application/pdf";
            case "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
            default -> "application/octet-stream";
        };
    }
}
