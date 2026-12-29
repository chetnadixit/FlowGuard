package com.flowguard.project;

import com.flowguard.auth.CurrentUser;
import com.flowguard.common.NotFoundException;
import com.flowguard.common.PageQuery;
import com.flowguard.common.PageResponse;
import com.flowguard.project.dto.CreateProjectRequest;
import com.flowguard.project.dto.ProjectResponse;
import org.springframework.data.domain.Page;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

/** Projects, and the one place that decides who may see or change them. */
@Service
public class ProjectService {

    private final ProjectRepository projectRepository;

    public ProjectService(ProjectRepository projectRepository) {
        this.projectRepository = projectRepository;
    }

    public ProjectResponse create(CreateProjectRequest request, CurrentUser user) {
        // The owner comes from the token, never from the request body.
        Project project = new Project(user.id(), request.name(), request.description());
        return ProjectResponse.from(projectRepository.save(project));
    }

    public PageResponse<ProjectResponse> list(PageQuery query, CurrentUser user) {
        Page<Project> projects = user.isAdmin()
                ? projectRepository.findAll(query.newestFirst())
                : projectRepository.findByOwnerId(user.id(), query.newestFirst());
        return PageResponse.from(projects, ProjectResponse::from);
    }

    public ProjectResponse get(Long projectId, CurrentUser user) {
        return ProjectResponse.from(findReadable(projectId, user));
    }

    /** For reading: the owner and admins. Anyone else gets 404, as if the project did not exist. */
    public Project findReadable(Long projectId, CurrentUser user) {
        return projectRepository.findById(projectId)
                .filter(project -> user.isAdmin() || isOwner(project, user))
                .orElseThrow(() -> new NotFoundException("Project not found"));
    }

    /** For changing: the owner only. An admin already knows the project exists, so 403 is the honest answer. */
    public Project findWritable(Long projectId, CurrentUser user) {
        Project project = findReadable(projectId, user);
        if (!isOwner(project, user)) {
            throw new AccessDeniedException("Admins have read-only access");
        }
        return project;
    }

    private static boolean isOwner(Project project, CurrentUser user) {
        return project.getOwnerId().equals(user.id());
    }
}
