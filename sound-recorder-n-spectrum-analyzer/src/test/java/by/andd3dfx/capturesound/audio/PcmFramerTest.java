package by.andd3dfx.capturesound.audio;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;

public class PcmFramerTest {

    @Test
    public void emitsOverlappingFramesAndCarriesOddByte() {
        byte[] pcm = pcm16((short) 1, (short) 2, (short) 3, (short) 4, (short) 5, (short) 6);
        PcmFramer framer = new PcmFramer(4, 2);

        List<short[]> frames = new ArrayList<>();
        int[] chunkSizes = {1, 2, 3, 5, 1};
        int offset = 0;
        for (int chunkSize : chunkSizes) {
            frames.addAll(framer.accept(pcm, offset, chunkSize));
            offset += chunkSize;
        }

        assertThat(frames.size(), is(2));
        assertThat(frames.get(0), is(new short[]{1, 2, 3, 4}));
        assertThat(frames.get(1), is(new short[]{3, 4, 5, 6}));
    }

    @Test
    public void doesNotEmitFrameUntilEnoughSamples() {
        PcmFramer framer = new PcmFramer(4, 2);

        assertThat(framer.accept(pcm16((short) 1, (short) 2, (short) 3), 0, 6).size(), is(0));
        List<short[]> frames = framer.accept(pcm16((short) 4), 0, 2);
        assertThat(frames.size(), is(1));
        assertThat(frames.get(0), is(new short[]{1, 2, 3, 4}));
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsInvalidHopSize() {
        new PcmFramer(4, 5);
    }

    private static byte[] pcm16(short... samples) {
        byte[] bytes = new byte[samples.length * 2];
        for (int i = 0; i < samples.length; i++) {
            bytes[i * 2] = (byte) (samples[i] & 0xFF);
            bytes[i * 2 + 1] = (byte) ((samples[i] >> 8) & 0xFF);
        }
        return bytes;
    }
}
