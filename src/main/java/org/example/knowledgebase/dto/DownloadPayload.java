package org.example.knowledgebase.dto;

import java.io.InputStream;

public record DownloadPayload(String fileName, String contentType, InputStream stream) {
}
