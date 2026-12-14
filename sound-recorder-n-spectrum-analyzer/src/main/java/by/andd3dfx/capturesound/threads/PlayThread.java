package by.andd3dfx.capturesound.threads;

import lombok.extern.slf4j.Slf4j;

import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.SourceDataLine;

@Slf4j
public class PlayThread implements Runnable {

    private static final int BUFFER_SIZE = 10_000;

    private final AudioInputStream audioInputStream;
    private final SourceDataLine sourceDataLine;
    private final Runnable onFinish;
    private final byte[] tempBuffer = new byte[BUFFER_SIZE];

    public PlayThread(AudioInputStream audioInputStream, SourceDataLine sourceDataLine) {
        this(audioInputStream, sourceDataLine, () -> {
        });
    }

    public PlayThread(AudioInputStream audioInputStream, SourceDataLine sourceDataLine, Runnable onFinish) {
        this.audioInputStream = audioInputStream;
        this.sourceDataLine = sourceDataLine;
        this.onFinish = onFinish;
    }

    public void start() {
        new Thread(this, "audio-playback").start();
    }

    @Override
    public void run() {
        try (audioInputStream; sourceDataLine) {
            int count;
            while ((count = audioInputStream.read(tempBuffer, 0, tempBuffer.length)) != -1) {
                if (count > 0) {
                    sourceDataLine.write(tempBuffer, 0, count);
                }
            }
            sourceDataLine.drain();
        } catch (Exception e) {
            log.error("Error during audio playback", e);
        } finally {
            try {
                onFinish.run();
            } catch (Exception e) {
                log.warn("Error in playback completion callback", e);
            }
        }
    }
}
