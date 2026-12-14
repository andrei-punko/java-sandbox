package by.andd3dfx.capturesound.audio;

import com.sun.jna.Pointer;
import lombok.extern.slf4j.Slf4j;

/**
 * Captures the default Windows render endpoint mix via WASAPI loopback.
 */
@Slf4j
public class WasapiLoopbackCapture implements LoopbackCapture {

    private static final int READ_POLL_TIMEOUT_MS = 100;
    private static final int POLL_INTERVAL_MS = 5;

    private final Object comLock = new Object();
    private final ByteRingBuffer pending = new ByteRingBuffer();

    private WasapiCom.MMDeviceEnumerator enumerator;
    private WasapiCom.MMDevice device;
    private WasapiCom.AudioClient audioClient;
    private WasapiCom.AudioCaptureClient captureClient;
    private Pointer mixFormatPointer;

    private PcmConverter pcmConverter;
    private int sampleRate;
    private String deviceName = "";
    private boolean comInitialized;
    private boolean started;
    private volatile boolean running;

    @Override
    public void open() throws CaptureException {
        WasapiCom.checkPlatform();
        WasapiCom.coInitialize();
        comInitialized = true;

        try {
            synchronized (comLock) {
                enumerator = WasapiCom.MMDeviceEnumerator.create();
                device = enumerator.getDefaultRenderEndpoint();
                deviceName = device.getId();

                audioClient = device.activateAudioClient();
                WaveFormatEx mixFormat = audioClient.getMixFormat();
                mixFormatPointer = mixFormat.getPointer();
                sampleRate = mixFormat.nSamplesPerSec;
                pcmConverter = new PcmConverter(mixFormat);

                audioClient.initializeLoopback(mixFormat);
                audioClient.getBufferSize();
                captureClient = audioClient.getCaptureClient();
                pending.clear();
                started = false;
                running = false;
            }
        } catch (RuntimeException e) {
            close();
            throw new CaptureException("Failed to open WASAPI loopback capture", e);
        }
    }

    @Override
    public void start() {
        synchronized (comLock) {
            if (audioClient == null) {
                throw new IllegalStateException("Loopback capture is not open");
            }
            audioClient.start();
            started = true;
            running = true;
        }
        System.out.println("WASAPI loopback: " + deviceName + " @ " + sampleRate + " Hz");
    }

    @Override
    public int read(byte[] buffer, int offset, int length) throws CaptureException {
        if (length == 0) {
            return 0;
        }
        if (!running) {
            return -1;
        }

        try {
            int waitedMs = 0;
            while (running && pending.isEmpty()) {
                boolean polled;
                synchronized (comLock) {
                    if (!running) {
                        break;
                    }
                    polled = pollPackets();
                }
                if (polled) {
                    waitedMs = 0;
                    continue;
                }
                if (waitedMs >= READ_POLL_TIMEOUT_MS) {
                    return 0;
                }
                Thread.sleep(POLL_INTERVAL_MS);
                waitedMs += POLL_INTERVAL_MS;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return -1;
        } catch (RuntimeException e) {
            throw new CaptureException("WASAPI read failed", e);
        }

        int bytesRead = pending.read(buffer, offset, length);
        if (bytesRead == 0 && !running) {
            return -1;
        }
        return bytesRead;
    }

    private boolean pollPackets() {
        if (captureClient == null) {
            return false;
        }
        int packetFrames = captureClient.getNextPacketSize();
        if (packetFrames == 0) {
            return false;
        }

        while (captureClient.getNextPacketSize() > 0) {
            WasapiCom.CaptureBuffer captureBuffer = captureClient.getBuffer();
            try {
                if (captureBuffer.hasDataDiscontinuity()) {
                    log.warn("WASAPI loopback reported a data discontinuity");
                }
                if (captureBuffer.hasTimestampError()) {
                    log.warn("WASAPI loopback reported a timestamp error");
                }
                byte[] pcm = pcmConverter.toMonoPcm16(captureBuffer);
                pending.write(pcm);
            } finally {
                captureClient.releaseBuffer(captureBuffer.frames());
            }
        }
        return true;
    }

    @Override
    public void stop() {
        running = false;
        synchronized (comLock) {
            if (audioClient != null && started) {
                try {
                    audioClient.stop();
                } catch (RuntimeException e) {
                    log.warn("Failed to stop WASAPI audio client", e);
                } finally {
                    started = false;
                }
            }
        }
        pending.clear();
    }

    @Override
    public void close() {
        stop();
        boolean shouldUninitializeCom = false;
        synchronized (comLock) {
            release(captureClient);
            captureClient = null;
            release(audioClient);
            audioClient = null;
            release(device);
            device = null;
            release(enumerator);
            enumerator = null;
            freeMixFormat();
            started = false;
            if (comInitialized) {
                comInitialized = false;
                shouldUninitializeCom = true;
            }
        }
        if (shouldUninitializeCom) {
            try {
                WasapiCom.coUninitialize();
            } catch (RuntimeException e) {
                log.warn("Failed to uninitialize COM", e);
            }
        }
    }

    private void freeMixFormat() {
        Pointer pointer = mixFormatPointer;
        mixFormatPointer = null;
        if (pointer != null) {
            try {
                WasapiCom.coTaskMemFree(pointer);
            } catch (RuntimeException e) {
                log.warn("Failed to free WASAPI mix format", e);
            }
        }
    }

    private static void release(com.sun.jna.platform.win32.COM.Unknown comObject) {
        if (comObject != null) {
            try {
                comObject.Release();
            } catch (RuntimeException e) {
                log.warn("Failed to release COM object", e);
            }
        }
    }

    @Override
    public int getSampleRate() {
        return sampleRate;
    }

    @Override
    public String getDeviceName() {
        return deviceName;
    }
}
