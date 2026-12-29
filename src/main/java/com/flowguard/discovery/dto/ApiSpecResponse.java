package com.flowguard.discovery.dto;

import com.flowguard.discovery.ApiSpec;
import java.time.Instant;
import java.util.List;

/** Warnings name the parts of the file that could not be read, so that nothing is skipped silently. */
public record ApiSpecResponse(
        Long id, Long projectId, String fileName, Instant uploadedAt, int endpointCount, List<String> warnings) {

    public static ApiSpecResponse from(ApiSpec spec, int endpointCount, List<String> warnings) {
        return new ApiSpecResponse(
                spec.getId(), spec.getProjectId(), spec.getFileName(), spec.getUploadedAt(), endpointCount, warnings);
    }
}
