package com.flowguard.project;

import com.flowguard.auth.CurrentUser;
import com.flowguard.common.PageQuery;
import com.flowguard.common.PageResponse;
import com.flowguard.project.dto.ApiSpecResponse;
import com.flowguard.project.dto.CreateProjectRequest;
import com.flowguard.project.dto.ProjectResponse;
import jakarta.validation.Valid;
import java.io.IOException;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/projects")
public class ProjectController {

    private final ProjectService projectService;
    private final ApiSpecService apiSpecService;

    public ProjectController(ProjectService projectService, ApiSpecService apiSpecService) {
        this.projectService = projectService;
        this.apiSpecService = apiSpecService;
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

    @PostMapping(path = "/{id}/spec", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ApiSpecResponse uploadSpec(
            @PathVariable Long id,
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal Jwt jwt) throws IOException {
        return apiSpecService.upload(id, file.getOriginalFilename(), file.getBytes(), CurrentUser.from(jwt));
    }
}
