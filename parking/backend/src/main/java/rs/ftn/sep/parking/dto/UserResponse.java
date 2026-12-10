package rs.ftn.sep.parking.dto;

import java.util.UUID;
import rs.ftn.sep.parking.model.Role;
import rs.ftn.sep.parking.model.AppUser;

public record UserResponse(UUID id, String email, String fullName, Role role, boolean mustChangePassword) {

    public static UserResponse from(AppUser user) {
        return new UserResponse(user.getId(), user.getUsername(), user.getFullName(), user.getRole(),
                user.isMustChangePassword());
    }
}
