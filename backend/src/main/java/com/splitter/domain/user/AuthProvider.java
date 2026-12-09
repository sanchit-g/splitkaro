package com.splitter.domain.user;

/** Where a user's identity comes from. The app never stores passwords of its own. */
public enum AuthProvider {

    GOOGLE;

    /**
     * Maps the provider named in configuration (Spring's OAuth2 registration id) to a
     * provider this app knows. Adding a second provider is a config entry plus a constant.
     *
     * @throws IllegalArgumentException if nothing matches the registration
     */
    public static AuthProvider fromRegistrationId(String registrationId) {
        for (AuthProvider provider : values()) {
            if (provider.name().equalsIgnoreCase(registrationId)) {
                return provider;
            }
        }
        throw new IllegalArgumentException("No auth provider is configured for '%s'".formatted(registrationId));
    }
}
