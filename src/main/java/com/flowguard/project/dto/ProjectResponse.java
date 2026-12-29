package com.flowguard.project.dto;

import com.flowguard.project.Project;
import java.time.Instant;

public record ProjectResponse(Long id, Long ownerId, String name, String description, Instant createdAt) {

    public static ProjectResponse from(Project project) {
        return new ProjectResponse(
                project.getId(),
                project.getOwnerId(),
                project.getName(),
                project.getDescription(),
                project.getCreatedAt());
    }
}
