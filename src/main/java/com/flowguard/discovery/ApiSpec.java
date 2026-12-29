package com.flowguard.discovery;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** One uploaded OpenAPI file. It never changes after it is saved. */
@Entity
@Table(name = "api_specs")
public class ApiSpec {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false)
    private Long projectId;

    @Column(nullable = false, updatable = false)
    private String fileName;

    @Column(nullable = false, updatable = false)
    private String content;

    @Column(nullable = false, updatable = false)
    private Instant uploadedAt;

    /** Required by JPA. */
    protected ApiSpec() {
    }

    public ApiSpec(Long projectId, String fileName, String content) {
        this.projectId = projectId;
        this.fileName = fileName;
        this.content = content;
        this.uploadedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Long getProjectId() {
        return projectId;
    }

    public String getFileName() {
        return fileName;
    }

    public String getContent() {
        return content;
    }

    public Instant getUploadedAt() {
        return uploadedAt;
    }
}
