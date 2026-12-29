package com.flowguard.discovery;

import com.flowguard.auth.CurrentUser;
import com.flowguard.common.PageQuery;
import com.flowguard.common.PageResponse;
import com.flowguard.discovery.dto.ApiSpecResponse;
import com.flowguard.discovery.dto.EndpointResponse;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/projects/{projectId}")
public class ApiSpecController {

    private final ApiSpecService apiSpecService;

    public ApiSpecController(ApiSpecService apiSpecService) {
        this.apiSpecService = apiSpecService;
    }

    @PostMapping(path = "/spec", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ApiSpecResponse upload(
            @PathVariable Long projectId,
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal Jwt jwt) throws IOException {
        return apiSpecService.upload(
                projectId, file.getOriginalFilename(), file.getBytes(), CurrentUser.from(jwt));
    }

    @GetMapping("/endpoints")
    public PageResponse<EndpointResponse> listEndpoints(
            @PathVariable Long projectId,
            @Valid @ParameterObject PageQuery query,
            @AuthenticationPrincipal Jwt jwt) {
        return apiSpecService.listEndpoints(projectId, query, CurrentUser.from(jwt));
    }
}
