package com.flowguard.discovery;

import com.flowguard.auth.CurrentUser;
import com.flowguard.common.NotFoundException;
import com.flowguard.common.PageQuery;
import com.flowguard.common.PageResponse;
import com.flowguard.discovery.dto.ApiSpecResponse;
import com.flowguard.discovery.dto.EndpointResponse;
import com.flowguard.project.Project;
import com.flowguard.project.ProjectService;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ApiSpecService {

    private final ProjectService projectService;
    private final SpecFileReader specFileReader;
    private final OpenApiParser openApiParser;
    private final EndpointExtractor endpointExtractor;
    private final ApiSpecRepository apiSpecRepository;
    private final EndpointRepository endpointRepository;

    public ApiSpecService(
            ProjectService projectService,
            SpecFileReader specFileReader,
            OpenApiParser openApiParser,
            EndpointExtractor endpointExtractor,
            ApiSpecRepository apiSpecRepository,
            EndpointRepository endpointRepository) {
        this.projectService = projectService;
        this.specFileReader = specFileReader;
        this.openApiParser = openApiParser;
        this.endpointExtractor = endpointExtractor;
        this.apiSpecRepository = apiSpecRepository;
        this.endpointRepository = endpointRepository;
    }

    /** One transaction: the file and its endpoints are saved together, or nothing is. */
    @Transactional
    public ApiSpecResponse upload(Long projectId, String originalName, byte[] bytes, CurrentUser user) {
        // Check the owner first, so that we do no work for someone who may not upload here.
        Project project = projectService.findWritable(projectId, user);

        String fileName = specFileReader.readFileName(originalName);
        String text = specFileReader.readText(bytes);
        ParsedSpec parsed = openApiParser.parse(fileName, text);

        ApiSpec spec = apiSpecRepository.save(new ApiSpec(project.getId(), fileName, text));
        List<Endpoint> endpoints = endpointExtractor.extract(spec.getId(), parsed.openApi());
        endpointRepository.saveAll(endpoints);
        return ApiSpecResponse.from(spec, endpoints.size(), parsed.warnings());
    }

    /** The endpoints of the latest file. The transaction stays open while the parameters are loaded. */
    @Transactional(readOnly = true)
    public PageResponse<EndpointResponse> listEndpoints(Long projectId, PageQuery query, CurrentUser user) {
        Project project = projectService.findReadable(projectId, user);
        Long specId = apiSpecRepository.findLatestId(project.getId())
                .orElseThrow(() -> new NotFoundException("This project has no OpenAPI file yet"));

        return PageResponse.from(
                endpointRepository.findBySpecId(specId, query.oldestFirst()), EndpointResponse::from);
    }
}
