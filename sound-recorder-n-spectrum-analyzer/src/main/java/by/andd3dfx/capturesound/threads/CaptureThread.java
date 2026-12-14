package by.andd3dfx.capturesound.threads;

import lombok.extern.slf4j.Slf4j;

import javax.sound.sampled.TargetDataLine;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

@Slf4j
public class CaptureThread implements Runnable {

    private static final int BUFFER_SIZE = 10_000;

    private final ByteArrayOutputStream byteArrayOutputStream;
    private final TargetDataLine targetDataLine;
    private final byte[] tempBuffer = new byte[BUFFER_SIZE];
    private final Thread thread;
    private volatile boolean stopCapture = false;

    public CaptureThread(TargetDataLine targetDataLine) {
        this.byteArrayOutputStream = new ByteArrayOutputStream();
        this.targetDataLine = targetDataLine;
        this.thread = new Thread(this, "audio-capture");
    }

    public void start() {
        thread.start();
    }

    @Override
    public void run() {
        try {
            while (!stopCapture) {
                int count = targetDataLine.read(tempBuffer, 0, tempBuffer.length);
                if (count > 0) {
                    byteArrayOutputStream.write(tempBuffer, 0, count);
                }
            }
        } catch (Exception e) {
            if (!stopCapture) {
                log.error("Error during audio capture", e);
            }
        } finally {
            try {
                byteArrayOutputStream.close();
            } catch (IOException e) {
                log.warn("Error closing capture output stream", e);
            }
            targetDataLine.close();
        }
    }

    public void stop() {
        stopCapture = true;
        try {
            targetDataLine.stop();
        } catch (RuntimeException e) {
            log.debug("Error stopping target data line", e);
        }
        try {
            targetDataLine.close();
        } catch (RuntimeException e) {
            log.debug("Error closing target data line", e);
        }
        thread.interrupt();
    }

    public void join(long timeoutMs) throws InterruptedException {
        thread.join(timeoutMs);
    }

    public boolean isAlive() {
        return thread.isAlive();
    }

    public ByteArrayOutputStream getByteArrayOutputStream() {
        return byteArrayOutputStream;
    }
}
