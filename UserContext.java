import java.util.function.Supplier;

/**
 * Holds the name of the user who is performing the current operation.
 *
 * A ThreadLocal is used so the entity listener can find out "who is doing this"
 * without the business code having to pass the user name around. Each thread
 * (for example, each web request) has its own value.
 */
public final class UserContext {

    public static final String DEFAULT_USER = "SYSTEM";

    private static final ThreadLocal<String> CURRENT_USER = new ThreadLocal<>();

    private UserContext() {
    }

    public static void setCurrentUser(String username) {
        if (username == null || username.isBlank()) {
            CURRENT_USER.remove();
        } else {
            CURRENT_USER.set(username.trim());
        }
    }

    /** Returns the current user, or "SYSTEM" if nobody has been set on this thread. */
    public static String getCurrentUser() {
        String user = CURRENT_USER.get();
        return user == null ? DEFAULT_USER : user;
    }

    /** Must be called when the request/thread is finished to avoid leaking the user to the next task. */
    public static void clear() {
        CURRENT_USER.remove();
    }

    /** Runs a block of code as the given user and then restores the previous user. */
    public static <T> T runAs(String username, Supplier<T> action) {
        String previous = CURRENT_USER.get();
        setCurrentUser(username);
        try {
            return action.get();
        } finally {
            if (previous == null) {
                CURRENT_USER.remove();
            } else {
                CURRENT_USER.set(previous);
            }
        }
    }
}
