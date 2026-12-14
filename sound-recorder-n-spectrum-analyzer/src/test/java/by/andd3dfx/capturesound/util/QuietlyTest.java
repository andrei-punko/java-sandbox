package by.andd3dfx.capturesound.util;

import org.junit.Test;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;

public class QuietlyTest {

    @Test
    public void closeSwallowsCloseException() {
        AtomicBoolean closed = new AtomicBoolean();
        Quietly.close(() -> {
            closed.set(true);
            throw new IOException("boom");
        });

        assertThat(closed.get(), is(true));
    }

    @Test
    public void closeIgnoresNull() {
        Quietly.close(null);
    }

    @Test
    public void runSwallowsRuntimeException() {
        AtomicBoolean executed = new AtomicBoolean();
        Quietly.run("test action", () -> {
            executed.set(true);
            throw new IllegalStateException("boom");
        });

        assertThat(executed.get(), is(true));
    }
}
