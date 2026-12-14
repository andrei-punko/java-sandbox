package by.andd3dfx.capturesound.fft;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.closeTo;
import static org.hamcrest.Matchers.is;

import by.andd3dfx.capturesound.dto.FrequencyInfoContainer;
import org.junit.Test;

public class FrequencyScannerTest {

    private static final int SAMPLE_RATE = 44_100;

    @Test
    public void emptyInputYieldsZeroDominantFrequency() {
        FrequencyScanner scanner = new FrequencyScanner();
        FrequencyInfoContainer r = scanner.extractFrequencyInfo(new short[0], SAMPLE_RATE);
        assertThat(r.maxFrequency(), closeTo(0.0, 1e-9));
    }

    @Test
    public void peakNearPureSineFrequency() {
        double targetHz = 1_000.0;
        int samples = 8_192;
        short[] pcm = sine(samples, SAMPLE_RATE, targetHz, 12_000.0);

        FrequencyScanner scanner = new FrequencyScanner();
        FrequencyInfoContainer r = scanner.extractFrequencyInfo(pcm, SAMPLE_RATE);

        double binWidth = (double) SAMPLE_RATE / (4.0 * samples);
        double toleranceHz = Math.max(8.0, 4.0 * binWidth);

        assertThat(r.maxFrequency(), closeTo(targetHz, toleranceHz));
    }

    @Test
    public void longInputIsSplitIntoFixedFramesWithBoundedSpectrumSize() {
        double targetHz = 440.0;
        int samples = 3 * FrequencyScanner.DEFAULT_FRAME_SIZE;
        short[] pcm = sine(samples, SAMPLE_RATE, targetHz, 12_000.0);

        FrequencyScanner scanner = new FrequencyScanner();
        FrequencyInfoContainer r = scanner.extractFrequencyInfo(pcm, SAMPLE_RATE);

        assertThat(r.maxFrequency(), closeTo(targetHz, 8.0));
        assertThat(r.magnitudes().length, is(4 * FrequencyScanner.DEFAULT_FRAME_SIZE / 2 + 1));
    }

    @Test
    public void dcOffsetDoesNotDominateSpectrum() {
        double targetHz = 1_000.0;
        int samples = 8_192;
        short[] pcm = new short[samples];
        for (int i = 0; i < samples; i++) {
            double v = 15_000.0
                    + 12_000.0 * Math.sin(2.0 * Math.PI * targetHz * i / SAMPLE_RATE);
            pcm[i] = (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, Math.round(v)));
        }

        FrequencyScanner scanner = new FrequencyScanner();
        FrequencyInfoContainer r = scanner.extractFrequencyInfo(pcm, SAMPLE_RATE);

        assertThat(r.maxFrequency(), closeTo(targetHz, 8.0));
    }

    @Test
    public void byteInputIsDecodedAsLittleEndianMonoPcm16() {
        double targetHz = 1_000.0;
        int samples = 8_192;
        short[] pcm = sine(samples, SAMPLE_RATE, targetHz, 12_000.0);
        byte[] bytes = new byte[pcm.length * 2];
        for (int i = 0; i < pcm.length; i++) {
            bytes[i * 2] = (byte) (pcm[i] & 0xFF);
            bytes[i * 2 + 1] = (byte) ((pcm[i] >> 8) & 0xFF);
        }

        FrequencyScanner scanner = new FrequencyScanner();
        FrequencyInfoContainer r = scanner.detectFrequency(bytes, SAMPLE_RATE);

        assertThat(r.maxFrequency(), closeTo(targetHz, 8.0));
    }

    private static short[] sine(int samples, int sampleRate, double freqHz, double amplitude) {
        short[] s = new short[samples];
        for (int i = 0; i < samples; i++) {
            double v = amplitude * Math.sin(2.0 * Math.PI * freqHz * i / sampleRate);
            s[i] = (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, Math.round(v)));
        }
        return s;
    }
}
