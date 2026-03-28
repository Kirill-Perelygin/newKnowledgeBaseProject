package org.example.knowledgebase.storage;

import org.springframework.web.multipart.MultipartFile;
import java.io.InputStream;

public interface FileStorageService {
    String saveFile(String storageKey, MultipartFile file);
    InputStream getFile(String storageKey);
    void deleteFile(String storageKey);
    boolean fileExists(String storageKey);
}

