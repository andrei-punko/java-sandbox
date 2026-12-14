package by.andd3dfx.capturesound.threads;

import by.andd3dfx.capturesound.util.Quietly;
import lombok.extern.slf4j.Slf4j;

import javax.sound.sampled.TargetDataLine;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

@Slf4j
public class CaptureThread implements Runnable {

    private static final int BUFFER_SIZE = 10_000;

    private final Path outputFile;
    private final OutputStream outputStream;
    private final TargetDataLine targetDataLine;
    private final byte[] tempBuffer = new byte[BUFFER_SIZE];
    private final Thread thread;
    private volatile boolean stopCapture = false;

    public CaptureThread(TargetDataLine targetDataLine, Path outputFile) throws IOException {
        this.outputFile = outputFile;
        this.outputStream = new BufferedOutputStream(Files.newOutputStream(outputFile));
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
                    outputStream.write(tempBuffer, 0, count);
                }
            }
        } catch (Exception e) {
            if (!stopCapture) {
                log.error("Error during audio capture", e);
            }
        } finally {
            Quietly.close(outputStream);
            Quietly.close(targetDataLine);
        }
    }

    public void stop() {
        stopCapture = true;
        Quietly.run("stopping target data line", targetDataLine::stop);
        Quietly.close(targetDataLine);
        thread.interrupt();
    }

    public void join(long timeoutMs) throws InterruptedException {
        thread.join(timeoutMs);
    }

    public boolean isAlive() {
        return thread.isAlive();
    }

    public Path getOutputFile() {
        return outputFile;
    }
}
