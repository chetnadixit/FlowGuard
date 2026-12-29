package com.flowguard.discovery;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "endpoint_parameters")
public class EndpointParameter {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "endpoint_id", updatable = false)
    private Endpoint endpoint;

    @Column(nullable = false)
    private String name;

    /** Where the parameter is sent: path, query, header or cookie. */
    @Column(nullable = false)
    private String location;

    /** Null when the file does not say. */
    private String type;

    @Column(nullable = false)
    private boolean required;

    /** Required by JPA. */
    protected EndpointParameter() {
    }

    EndpointParameter(Endpoint endpoint, String name, String location, String type, boolean required) {
        this.endpoint = endpoint;
        this.name = name;
        this.location = location;
        this.type = type;
        this.required = required;
    }

    public String getName() {
        return name;
    }

    public String getLocation() {
        return location;
    }

    public String getType() {
        return type;
    }

    public boolean isRequired() {
        return required;
    }
}
