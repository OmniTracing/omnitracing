package io.omnitracing.observation.observequeryservice.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserContext {

    private String caller;
    private String userName;

    private static final InheritableThreadLocal<UserContext> CURRENT_USER = new InheritableThreadLocal<>();

    public static void setCurrentUser(UserContext user) {
        CURRENT_USER.set(user);
    }

    public static UserContext getCurrentUser() {
        return CURRENT_USER.get();
    }

    public static void clear() {
        CURRENT_USER.remove();
    }
}
