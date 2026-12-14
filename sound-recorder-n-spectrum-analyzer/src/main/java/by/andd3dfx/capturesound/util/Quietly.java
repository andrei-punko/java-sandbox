package by.andd3dfx.capturesound.util;

import lombok.extern.slf4j.Slf4j;

@Slf4j
public final class Quietly {

    private Quietly() {
    }

    public static void close(AutoCloseable resource) {
        if (resource == null) {
            return;
        }
        try {
            resource.close();
        } catch (Exception e) {
            log.debug("Error closing {}", resource.getClass().getSimpleName(), e);
        }
    }

    public static void run(String actionName, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException e) {
            log.debug("Error during {}", actionName, e);
        }
    }
}
