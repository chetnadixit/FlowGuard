package com.flowguard.discovery;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;

/** One method on one path, for example GET /orders/{id}. */
@Entity
@Table(name = "endpoints")
public class Endpoint {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false)
    private Long specId;

    @Column(nullable = false)
    private String path;

    @Column(nullable = false)
    private String method;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AuthRequirement authRequirement;

    /** Cascade: saving an endpoint also saves its parameters. */
    @OneToMany(mappedBy = "endpoint", cascade = CascadeType.ALL)
    @OrderBy("id")
    private List<EndpointParameter> parameters = new ArrayList<>();

    /** Required by JPA. */
    protected Endpoint() {
    }

    public Endpoint(Long specId, String path, String method, AuthRequirement authRequirement) {
        this.specId = specId;
        this.path = path;
        this.method = method;
        this.authRequirement = authRequirement;
    }

    public void addParameter(String name, String location, String type, boolean required) {
        parameters.add(new EndpointParameter(this, name, location, type, required));
    }

    public Long getId() {
        return id;
    }

    public Long getSpecId() {
        return specId;
    }

    public String getPath() {
        return path;
    }

    public String getMethod() {
        return method;
    }

    public AuthRequirement getAuthRequirement() {
        return authRequirement;
    }

    public List<EndpointParameter> getParameters() {
        return parameters;
    }
}
