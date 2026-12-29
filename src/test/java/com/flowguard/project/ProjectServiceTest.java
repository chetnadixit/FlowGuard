package com.flowguard.project;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.flowguard.auth.CurrentUser;
import com.flowguard.common.NotFoundException;
import com.flowguard.common.PageQuery;
import com.flowguard.project.dto.CreateProjectRequest;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
class ProjectServiceTest {

    private static final CurrentUser OWNER = new CurrentUser(1L, false);
    private static final CurrentUser STRANGER = new CurrentUser(2L, false);
    private static final CurrentUser ADMIN = new CurrentUser(3L, true);

    private final Project project = new Project(OWNER.id(), "Shop", null);

    @Mock
    private ProjectRepository projectRepository;

    @InjectMocks
    private ProjectService projectService;

    @Test
    void createMakesTheCallerTheOwner() {
        when(projectRepository.save(any())).thenAnswer(call -> call.getArgument(0));

        var response = projectService.create(new CreateProjectRequest("Shop", "My shop"), OWNER);

        assertThat(response.ownerId()).isEqualTo(OWNER.id());
        assertThat(response.name()).isEqualTo("Shop");
    }

    @Test
    void aUserListsOnlyTheirOwnProjects() {
        when(projectRepository.findByOwnerId(eq(OWNER.id()), any())).thenReturn(Page.empty());

        projectService.list(new PageQuery(null, null), OWNER);

        verify(projectRepository, never()).findAll(any(Pageable.class));
    }

    @Test
    void anAdminListsAllProjects() {
        when(projectRepository.findAll(any(Pageable.class))).thenReturn(Page.empty());

        projectService.list(new PageQuery(null, null), ADMIN);

        verify(projectRepository, never()).findByOwnerId(any(), any());
    }

    @Test
    void theOwnerCanReadAndChangeAProject() {
        when(projectRepository.findById(10L)).thenReturn(Optional.of(project));

        assertThat(projectService.findReadable(10L, OWNER)).isSameAs(project);
        assertThat(projectService.findWritable(10L, OWNER)).isSameAs(project);
    }

    @Test
    void aStrangerIsToldThatTheProjectDoesNotExist() {
        when(projectRepository.findById(10L)).thenReturn(Optional.of(project));

        assertThatThrownBy(() -> projectService.findReadable(10L, STRANGER)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> projectService.findWritable(10L, STRANGER)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void anAdminCanReadButNotChangeAProject() {
        when(projectRepository.findById(10L)).thenReturn(Optional.of(project));

        assertThat(projectService.findReadable(10L, ADMIN)).isSameAs(project);
        assertThatThrownBy(() -> projectService.findWritable(10L, ADMIN)).isInstanceOf(AccessDeniedException.class);
    }
}
