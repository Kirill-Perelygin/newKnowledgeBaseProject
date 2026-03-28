package org.example.knowledgebase.model;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
public enum Folder {
    CORPORATE_DOCUMENTS("corporateDocuments", "Корпоративные документы компании"),
    COUNTERPARTY_DOCUMENTS("counterpartyDocuments", "Документы о контрагентах компании"),
    COMPANY_LIFE_DOCUMENTS("companyLifeDocuments", "Документы об общественной жизни компании");

    private final String id;
    private final String name;

    Folder(String id, String name) {
        this.id = id;
        this.name = name;
    }

    public static java.util.Optional<Folder> fromId(String folderId) {
        if (folderId == null) {
            return java.util.Optional.empty();
        }
        for (Folder f : values()) {
            if (f.id.equals(folderId)) {
                return java.util.Optional.of(f);
            }
        }
        return java.util.Optional.empty();
    }
}


