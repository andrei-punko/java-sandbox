package by.andd3dfx.capturesound.fft;

import by.andd3dfx.capturesound.audio.PcmFramer;
import by.andd3dfx.capturesound.dto.FrequencyInfoContainer;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Computes the dominant frequency of a raw 16-bit little-endian mono PCM file
 * without loading the whole recording into memory.
 */
public class AudioFileFrequencyAnalyzer {

    private static final int READ_BUFFER_SIZE = 10_000;

    private final FrequencyScanner frequencyScanner = new FrequencyScanner();

    public double detectDominantFrequency(Path audioFile, int sampleRate) throws IOException {
        PcmFramer framer = new PcmFramer();
        byte[] buffer = new byte[READ_BUFFER_SIZE];
        double[] accumulatedMagnitudes = null;
        double[] frequencies = null;
        int frameCount = 0;

        try (InputStream input = new BufferedInputStream(Files.newInputStream(audioFile))) {
            int count;
            while ((count = input.read(buffer)) != -1) {
                for (short[] frame : framer.accept(buffer, 0, count)) {
                    FrequencyInfoContainer info = frequencyScanner.extractFrequencyInfo(frame, sampleRate);
                    if (accumulatedMagnitudes == null) {
                        frequencies = info.frequencies();
                        accumulatedMagnitudes = new double[info.magnitudes().length];
                    }
                    double[] magnitudes = info.magnitudes();
                    for (int i = 0; i < accumulatedMagnitudes.length; i++) {
                        accumulatedMagnitudes[i] += magnitudes[i];
                    }
                    frameCount++;
                }
            }
        }

        if (frameCount == 0) {
            return frequencyScanner.detectFrequency(Files.readAllBytes(audioFile), sampleRate).maxFrequency();
        }

        int maxIndex = 0;
        double maxMagnitude = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < accumulatedMagnitudes.length; i++) {
            double magnitude = accumulatedMagnitudes[i] / frameCount;
            if (magnitude > maxMagnitude) {
                maxMagnitude = magnitude;
                maxIndex = i;
            }
        }
        return frequencies[maxIndex];
    }
}
