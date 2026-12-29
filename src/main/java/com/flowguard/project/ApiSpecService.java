package com.flowguard.project;

import com.flowguard.auth.CurrentUser;
import com.flowguard.project.dto.ApiSpecResponse;
import org.springframework.stereotype.Service;

@Service
public class ApiSpecService {

    private final ProjectService projectService;
    private final SpecFileReader specFileReader;
    private final ApiSpecRepository apiSpecRepository;

    public ApiSpecService(
            ProjectService projectService, SpecFileReader specFileReader, ApiSpecRepository apiSpecRepository) {
        this.projectService = projectService;
        this.specFileReader = specFileReader;
        this.apiSpecRepository = apiSpecRepository;
    }

    public ApiSpecResponse upload(Long projectId, String originalName, byte[] bytes, CurrentUser user) {
        // Check the owner first, so that we do no work for someone who may not upload here.
        Project project = projectService.findWritable(projectId, user);

        String fileName = specFileReader.readFileName(originalName);
        String content = specFileReader.readContent(fileName, bytes);
        return ApiSpecResponse.from(apiSpecRepository.save(new ApiSpec(project.getId(), fileName, content)));
    }
}
