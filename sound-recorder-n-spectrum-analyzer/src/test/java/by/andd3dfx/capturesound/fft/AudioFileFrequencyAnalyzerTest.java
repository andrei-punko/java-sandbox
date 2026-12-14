package by.andd3dfx.capturesound.fft;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.closeTo;

public class AudioFileFrequencyAnalyzerTest {

    private static final int SAMPLE_RATE = 44_100;

    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    @Test
    public void detectsFrequencyFromStreamedFile() throws IOException {
        Path file = temporaryFolder.newFile("long.pcm").toPath();
        int samples = 3 * FrequencyScanner.DEFAULT_FRAME_SIZE;
        Files.write(file, sinePcm16(samples, 440.0, 12_000.0));

        double frequency = new AudioFileFrequencyAnalyzer().detectDominantFrequency(file, SAMPLE_RATE);

        assertThat(frequency, closeTo(440.0, 8.0));
    }

    @Test
    public void detectsFrequencyFromShortFile() throws IOException {
        Path file = temporaryFolder.newFile("short.pcm").toPath();
        Files.write(file, sinePcm16(2_000, 1_000.0, 12_000.0));

        double frequency = new AudioFileFrequencyAnalyzer().detectDominantFrequency(file, SAMPLE_RATE);

        assertThat(frequency, closeTo(1_000.0, 8.0));
    }

    private static byte[] sinePcm16(int samples, double frequencyHz, double amplitude) {
        byte[] bytes = new byte[samples * 2];
        for (int i = 0; i < samples; i++) {
            double value = amplitude * Math.sin(2.0 * Math.PI * frequencyHz * i / SAMPLE_RATE);
            short sample = (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, Math.round(value)));
            bytes[i * 2] = (byte) (sample & 0xFF);
            bytes[i * 2 + 1] = (byte) ((sample >> 8) & 0xFF);
        }
        return bytes;
    }
}
