package com.flowguard.discovery.dto;

import com.flowguard.discovery.AuthRequirement;
import com.flowguard.discovery.Endpoint;
import com.flowguard.discovery.EndpointParameter;
import java.util.List;

public record EndpointResponse(
        Long id, String path, String method, AuthRequirement authRequirement, List<Parameter> parameters) {

    public record Parameter(String name, String location, String type, boolean required) {

        static Parameter from(EndpointParameter parameter) {
            return new Parameter(
                    parameter.getName(), parameter.getLocation(), parameter.getType(), parameter.isRequired());
        }
    }

    public static EndpointResponse from(Endpoint endpoint) {
        return new EndpointResponse(
                endpoint.getId(),
                endpoint.getPath(),
                endpoint.getMethod(),
                endpoint.getAuthRequirement(),
                endpoint.getParameters().stream().map(Parameter::from).toList());
    }
}
