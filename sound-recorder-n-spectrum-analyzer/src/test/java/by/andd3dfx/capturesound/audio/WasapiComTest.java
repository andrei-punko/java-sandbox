package by.andd3dfx.capturesound.audio;

import org.junit.Test;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;

public class WasapiComTest {

    @Test
    public void captureBufferRecognizesFlags() {
        WasapiCom.CaptureBuffer silent = new WasapiCom.CaptureBuffer(null, 1, 0x2);
        assertThat(silent.isSilent(), is(true));
        assertThat(silent.hasDataDiscontinuity(), is(false));
        assertThat(silent.hasTimestampError(), is(false));

        WasapiCom.CaptureBuffer discontinuity = new WasapiCom.CaptureBuffer(null, 1, 0x1);
        assertThat(discontinuity.isSilent(), is(false));
        assertThat(discontinuity.hasDataDiscontinuity(), is(true));
        assertThat(discontinuity.hasTimestampError(), is(false));

        WasapiCom.CaptureBuffer timestampError = new WasapiCom.CaptureBuffer(null, 1, 0x4);
        assertThat(timestampError.isSilent(), is(false));
        assertThat(timestampError.hasDataDiscontinuity(), is(false));
        assertThat(timestampError.hasTimestampError(), is(true));
    }
}
