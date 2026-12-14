package by.andd3dfx.capturesound.audio;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Accumulates 16-bit little-endian mono PCM bytes into fixed-size overlapping FFT frames.
 * <p>
 * Handles arbitrary read chunk sizes, including odd byte counts, by carrying an incomplete sample
 * over to the next {@link #accept(byte[], int, int)} call.
 */
public final class PcmFramer {

    public static final int DEFAULT_FRAME_SIZE = 8_192;
    public static final int DEFAULT_HOP_SIZE = 4_096;

    private final int frameSize;
    private final int hopSize;
    private short[] buffer;
    private int bufferedSamples;
    private int pendingLowByte = -1;

    public PcmFramer() {
        this(DEFAULT_FRAME_SIZE, DEFAULT_HOP_SIZE);
    }

    public PcmFramer(int frameSize, int hopSize) {
        if (frameSize <= 0) {
            throw new IllegalArgumentException("frameSize must be positive");
        }
        if (hopSize <= 0 || hopSize > frameSize) {
            throw new IllegalArgumentException("hopSize must be in range 1..frameSize");
        }
        this.frameSize = frameSize;
        this.hopSize = hopSize;
        this.buffer = new short[frameSize];
    }

    public List<short[]> accept(byte[] data, int offset, int length) {
        if (offset < 0 || length < 0 || offset + length > data.length) {
            throw new IndexOutOfBoundsException("Invalid data range");
        }

        List<short[]> frames = new ArrayList<>();
        int index = offset;
        int end = offset + length;
        if (pendingLowByte >= 0 && index < end) {
            int sample = pendingLowByte | ((data[index++] & 0xFF) << 8);
            appendSample((short) sample, frames);
            pendingLowByte = -1;
        }
        while (index + 1 < end) {
            int sample = (data[index] & 0xFF) | ((data[index + 1] & 0xFF) << 8);
            appendSample((short) sample, frames);
            index += 2;
        }
        if (index < end) {
            pendingLowByte = data[index] & 0xFF;
        }
        return frames;
    }

    private void appendSample(short sample, List<short[]> frames) {
        ensureCapacity(bufferedSamples + 1);
        buffer[bufferedSamples++] = sample;
        while (bufferedSamples >= frameSize) {
            frames.add(Arrays.copyOf(buffer, frameSize));
            int remaining = bufferedSamples - hopSize;
            System.arraycopy(buffer, hopSize, buffer, 0, remaining);
            bufferedSamples = remaining;
        }
    }

    private void ensureCapacity(int required) {
        if (required <= buffer.length) {
            return;
        }
        buffer = Arrays.copyOf(buffer, Math.max(required, buffer.length * 2));
    }
}
