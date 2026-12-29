package com.flowguard.discovery;

public enum AuthRequirement {
    REQUIRED,
    /** The API accepts a login but also works without one. */
    OPTIONAL,
    NONE
}
