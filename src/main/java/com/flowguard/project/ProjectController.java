package com.flowguard.project;

import com.flowguard.auth.CurrentUser;
import com.flowguard.common.PageQuery;
import com.flowguard.common.PageResponse;
import com.flowguard.project.dto.CreateProjectRequest;
import com.flowguard.project.dto.ProjectResponse;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/projects")
public class ProjectController {

    private final ProjectService projectService;

    public ProjectController(ProjectService projectService) {
        this.projectService = projectService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProjectResponse create(
            @Valid @RequestBody CreateProjectRequest request, @AuthenticationPrincipal Jwt jwt) {
        return projectService.create(request, CurrentUser.from(jwt));
    }

    @GetMapping
    public PageResponse<ProjectResponse> list(
            @Valid @ParameterObject PageQuery query, @AuthenticationPrincipal Jwt jwt) {
        return projectService.list(query, CurrentUser.from(jwt));
    }

    @GetMapping("/{id}")
    public ProjectResponse get(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return projectService.get(id, CurrentUser.from(jwt));
    }
}
