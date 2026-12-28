package health.ashwadhama.user;

import java.util.UUID;

public record UserProfile(UUID id, String fullName, String email) {}
