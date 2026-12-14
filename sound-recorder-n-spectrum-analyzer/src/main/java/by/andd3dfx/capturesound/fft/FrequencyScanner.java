package by.andd3dfx.capturesound.fft;

import by.andd3dfx.capturesound.dto.FrequencyInfoContainer;
import org.jtransforms.fft.DoubleFFT_1D;

import java.util.Arrays;

/**
 * Frequency extraction taken from this page:
 * <p>
 * https://stackoverflow.com/questions/7649003/jtransforms-fft-in-android-from-pcm-data
 * <p>
 * FFT output: {@link DoubleFFT_1D#realForwardFull(double[])} (same layout as in JTransforms
 * {@code testRealForwardFull}); magnitudes for bins {@code 0..n/2} only.
 */
public class FrequencyScanner {

    public static final int DEFAULT_FRAME_SIZE = 8_192;
    private static final int ZERO_PADDING_FACTOR = 4;
    private static final int FFT_LENGTH = DEFAULT_FRAME_SIZE * ZERO_PADDING_FACTOR;
    private static final int ONE_SIDED_BINS = FFT_LENGTH / 2 + 1;
    private static final int HOP_SIZE = DEFAULT_FRAME_SIZE / 2;

    private final DoubleFFT_1D fft = new DoubleFFT_1D(FFT_LENGTH);
    private final double[] fftBuffer = new double[FFT_LENGTH * 2];
    private double[] windowFilter = new double[0];
    private double windowSum;

    public FrequencyInfoContainer detectFrequency(byte[] audioData, int sampleRate) {
        int totalSamples = audioData.length / 2;
        if (totalSamples == 0) {
            return emptyResult();
        }
        return analyze(totalSamples, sampleRate, index -> {
            int byteIndex = index * 2;
            return (short) ((audioData[byteIndex] & 0xFF) | (audioData[byteIndex + 1] << 8));
        });
    }

    /**
     * extract the dominant frequency from 16bit PCM data.
     * <p>
     * Long input is split into fixed-size overlapping frames; their normalized magnitude spectra are averaged,
     * so memory usage stays bounded regardless of input length.
     *
     * @param sampleData an array containing the raw 16bit PCM data.
     * @param sampleRate the sample rate (in HZ) of sampleData
     * @return an approximation of the dominant frequency in sampleData
     */
    public FrequencyInfoContainer extractFrequencyInfo(short[] sampleData, int sampleRate) {
        if (sampleData.length == 0) {
            return emptyResult();
        }
        return analyze(sampleData.length, sampleRate, index -> sampleData[index]);
    }

    private static FrequencyInfoContainer emptyResult() {
        return new FrequencyInfoContainer(new double[0], new double[0], 0.0);
    }

    private synchronized FrequencyInfoContainer analyze(int totalSamples, int sampleRate, SampleProvider samples) {
        double[] accumulatedMagnitudes = new double[ONE_SIDED_BINS];
        int frameCount = 0;
        int offset = 0;
        while (offset < totalSamples) {
            int frameLength = Math.min(DEFAULT_FRAME_SIZE, totalSamples - offset);
            accumulateFrameMagnitudes(samples, offset, frameLength, accumulatedMagnitudes);
            frameCount++;
            if (offset + frameLength >= totalSamples) {
                break;
            }
            offset += HOP_SIZE;
        }

        double[] frequencies = new double[ONE_SIDED_BINS];
        double[] magnitudes = new double[ONE_SIDED_BINS];
        double maxMag = Double.NEGATIVE_INFINITY;
        int maxInd = 0;
        for (int i = 0; i < ONE_SIDED_BINS; i++) {
            frequencies[i] = (double) sampleRate * i / FFT_LENGTH;
            magnitudes[i] = accumulatedMagnitudes[i] / frameCount;
            if (magnitudes[i] > maxMag) {
                maxMag = magnitudes[i];
                maxInd = i;
            }
        }
        double maxFrequency = (double) sampleRate * maxInd / FFT_LENGTH;
        return new FrequencyInfoContainer(frequencies, magnitudes, maxFrequency);
    }

    private void accumulateFrameMagnitudes(SampleProvider samples, int offset, int frameLength,
                                           double[] accumulatedMagnitudes) {
        rebuildHammingWindowIfNeeded(frameLength);
        Arrays.fill(fftBuffer, 0.0);
        double sum = 0;
        for (int i = 0; i < frameLength; i++) {
            double sample = samples.get(offset + i);
            fftBuffer[i] = sample;
            sum += sample;
        }
        double mean = sum / frameLength;
        for (int i = 0; i < frameLength; i++) {
            fftBuffer[i] = (fftBuffer[i] - mean) * windowFilter[i];
        }
        fft.realForwardFull(fftBuffer);

        for (int i = 0; i < ONE_SIDED_BINS; i++) {
            double re = fftBuffer[2 * i];
            double im = fftBuffer[2 * i + 1];
            double magnitude = Math.sqrt(re * re + im * im) / windowSum;
            accumulatedMagnitudes[i] += magnitude;
        }
    }

    /**
     * Build a Hamming window filter for samples of a given size
     * <p>
     * See <a href="http://www.labbookpages.co.uk/audio/firWindowing.html#windows">link</a> for details
     *
     * @param size the sample size for which the filter will be created
     */
    private void rebuildHammingWindowIfNeeded(int size) {
        // Build new window only if requested size differs from size of existing window
        if (windowFilter.length == size) {
            return;
        }

        windowFilter = new double[size];
        double sum = 0;
        for (int i = 0; i < size; ++i) {
            windowFilter[i] = size == 1
                    ? 1.0
                    : 0.54 - 0.46 * Math.cos(2 * Math.PI * i / (size - 1.0));
            sum += windowFilter[i];
        }
        windowSum = sum;
    }

    @FunctionalInterface
    private interface SampleProvider {
        short get(int index);
    }
}
