package com.flowguard.project.dto;

import com.flowguard.project.ApiSpec;
import java.time.Instant;

public record ApiSpecResponse(Long id, Long projectId, String fileName, Instant uploadedAt) {

    public static ApiSpecResponse from(ApiSpec spec) {
        return new ApiSpecResponse(spec.getId(), spec.getProjectId(), spec.getFileName(), spec.getUploadedAt());
    }
}
