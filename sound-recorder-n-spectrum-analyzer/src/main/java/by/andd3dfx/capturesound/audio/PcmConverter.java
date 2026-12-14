package by.andd3dfx.capturesound.audio;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Converts WASAPI mix-format PCM to 16-bit little-endian mono bytes for FFT.
 */
public final class PcmConverter {

    private final int formatTag;
    private final int channels;
    private final int containerBitsPerSample;
    private final int validBitsPerSample;
    private final int bytesPerSample;
    private final int frameBytes;

    public PcmConverter(WaveFormatEx format) {
        this.formatTag = format.effectiveFormatTag();
        this.channels = Short.toUnsignedInt(format.nChannels);
        this.containerBitsPerSample = format.containerBitsPerSample();
        this.validBitsPerSample = format.effectiveBitsPerSample();

        if (channels <= 0) {
            throw new IllegalArgumentException("Invalid channel count: " + channels);
        }
        if (containerBitsPerSample <= 0 || containerBitsPerSample % 8 != 0) {
            throw new IllegalArgumentException(
                    "Invalid PCM container bit depth: " + containerBitsPerSample);
        }
        if (validBitsPerSample <= 0 || validBitsPerSample > containerBitsPerSample) {
            throw new IllegalArgumentException(
                    "Invalid valid bits per sample: " + validBitsPerSample
                            + " for container " + containerBitsPerSample);
        }

        validateFormatTag();
        this.bytesPerSample = containerBitsPerSample / 8;
        int minimumFrameBytes = channels * bytesPerSample;
        int declaredBlockAlign = Short.toUnsignedInt(format.nBlockAlign);
        this.frameBytes = declaredBlockAlign > 0 ? declaredBlockAlign : minimumFrameBytes;
        if (frameBytes < minimumFrameBytes) {
            throw new IllegalArgumentException(
                    "Invalid block align: " + frameBytes + " for frame size " + minimumFrameBytes);
        }
    }

    private void validateFormatTag() {
        switch (formatTag) {
            case WaveFormatEx.WAVE_FORMAT_PCM -> {
                if (containerBitsPerSample != 8 && containerBitsPerSample != 16
                        && containerBitsPerSample != 24 && containerBitsPerSample != 32) {
                    throw new IllegalArgumentException(
                            "Unsupported PCM container bit depth: " + containerBitsPerSample);
                }
            }
            case WaveFormatEx.WAVE_FORMAT_IEEE_FLOAT -> {
                if (containerBitsPerSample != 32) {
                    throw new IllegalArgumentException(
                            "Unsupported float bit depth: " + containerBitsPerSample);
                }
            }
            default -> throw new IllegalArgumentException(
                    "Unsupported audio format tag: 0x" + Integer.toHexString(formatTag));
        }
    }

    public byte[] toMonoPcm16(WasapiCom.CaptureBuffer buffer) {
        if (buffer.frames() <= 0) {
            return new byte[0];
        }
        if (buffer.isSilent()) {
            return new byte[buffer.frames() * 2];
        }

        return switch (formatTag) {
            case WaveFormatEx.WAVE_FORMAT_PCM -> pcmToMono16(buffer);
            case WaveFormatEx.WAVE_FORMAT_IEEE_FLOAT -> floatToMono16(buffer);
            default -> throw new IllegalArgumentException(
                    "Unsupported audio format tag: 0x" + Integer.toHexString(formatTag));
        };
    }

    private byte[] pcmToMono16(WasapiCom.CaptureBuffer buffer) {
        byte[] raw = readRawFrames(buffer);
        short[] mono = new short[buffer.frames()];

        for (int i = 0; i < buffer.frames(); i++) {
            int frameOffset = i * frameBytes;
            long sum = 0;
            for (int ch = 0; ch < channels; ch++) {
                int sampleOffset = frameOffset + ch * bytesPerSample;
                sum += readPcmSample(raw, sampleOffset);
            }
            mono[i] = (short) (sum / channels);
        }

        return shortsToBytes(mono);
    }

    private short readPcmSample(byte[] raw, int offset) {
        return switch (containerBitsPerSample) {
            case 8 -> (short) (((raw[offset] & 0xFF) - 128) << 8);
            case 16 -> (short) ((raw[offset] & 0xFF) | ((raw[offset + 1] & 0xFF) << 8));
            case 24 -> {
                int value = (raw[offset] & 0xFF)
                        | ((raw[offset + 1] & 0xFF) << 8)
                        | (raw[offset + 2] << 16);
                yield (short) (value >> 8);
            }
            case 32 -> {
                int value = (raw[offset] & 0xFF)
                        | ((raw[offset + 1] & 0xFF) << 8)
                        | ((raw[offset + 2] & 0xFF) << 16)
                        | (raw[offset + 3] << 24);
                yield (short) (value >> 16);
            }
            default -> throw new IllegalArgumentException(
                    "Unsupported PCM container bit depth: " + containerBitsPerSample);
        };
    }

    private byte[] floatToMono16(WasapiCom.CaptureBuffer buffer) {
        byte[] raw = readRawFrames(buffer);
        ByteBuffer bb = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN);
        short[] mono = new short[buffer.frames()];

        for (int i = 0; i < buffer.frames(); i++) {
            int frameOffset = i * frameBytes;
            float sum = 0;
            for (int ch = 0; ch < channels; ch++) {
                sum += bb.getFloat(frameOffset + ch * bytesPerSample);
            }
            float sample = sum / channels;
            if (Float.isNaN(sample)) {
                sample = 0f;
            }
            sample = Math.max(-1f, Math.min(1f, sample));
            mono[i] = (short) Math.round(sample * 32767f);
        }

        return shortsToBytes(mono);
    }

    private byte[] readRawFrames(WasapiCom.CaptureBuffer buffer) {
        return buffer.data().getByteArray(0, buffer.frames() * frameBytes);
    }

    private static byte[] shortsToBytes(short[] mono) {
        byte[] out = new byte[mono.length * 2];
        ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(mono);
        return out;
    }
}
