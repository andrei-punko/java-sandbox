package by.andd3dfx.capturesound;

import by.andd3dfx.capturesound.fft.AudioFileFrequencyAnalyzer;
import by.andd3dfx.capturesound.threads.CaptureThread;
import by.andd3dfx.capturesound.threads.PlayThread;
import by.andd3dfx.capturesound.util.Quietly;
import lombok.extern.slf4j.Slf4j;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;
import javax.sound.sampled.TargetDataLine;
import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.atomic.AtomicReference;

/**
 * <pre>
 * Microphone sound recorder/player
 *
 * Press [Start] button to start recording
 * Press [Stop] button to stop recording
 * Press [Playback] button to start play of recorded audio
 *
 * Main frequency printed into console after that
 * </pre>
 */
@Slf4j
public class AudioCaptureApp extends JFrame {

    public static void main(String[] args) {
        AudioCaptureApp app = new AudioCaptureApp();
        app.setVisible(true);
        app.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
    }

    public AudioCaptureApp() {
        AudioFileFrequencyAnalyzer frequencyAnalyzer = new AudioFileFrequencyAnalyzer();

        setSize(400, 80);
        setLocation(100, 100);
        this.setLayout(new GridLayout(1, 3, 20, 20));
        this.setResizable(false);

        final JButton startButton = new JButton("Start");
        final JButton stopButton = new JButton("Stop");
        final JButton playButton = new JButton("Playback");

        add(startButton);
        add(stopButton);
        add(playButton);

        startButton.setEnabled(true);
        stopButton.setEnabled(false);
        playButton.setEnabled(false);

        final AtomicReference<CaptureThread> captureThread = new AtomicReference<>();
        final AtomicReference<Path> recordedFile = new AtomicReference<>();

        startButton.addActionListener(e -> {
            startButton.setEnabled(false);
            stopButton.setEnabled(false);
            playButton.setEnabled(false);

            AudioFormat audioFormat = buildAudioFormat();
            DataLine.Info dataLineInfo = new DataLine.Info(TargetDataLine.class, audioFormat);
            TargetDataLine targetDataLine = null;
            Path newFile = null;
            try {
                newFile = Files.createTempFile("sound-recorder-", ".pcm");
                newFile.toFile().deleteOnExit();
                targetDataLine = (TargetDataLine) AudioSystem.getLine(dataLineInfo);
                targetDataLine.open(audioFormat);
                targetDataLine.start();

                CaptureThread capture = new CaptureThread(targetDataLine, newFile);
                capture.start();
                captureThread.set(capture);
                stopButton.setEnabled(true);
            } catch (IOException | LineUnavailableException | RuntimeException ex) {
                log.error("Error opening target data line for recording", ex);
                Quietly.close(targetDataLine);
                captureThread.set(null);
                deleteQuietly(newFile);
                startButton.setEnabled(true);
                playButton.setEnabled(hasRecording(recordedFile.get()));
            }
        });

        stopButton.addActionListener(e -> {
            stopButton.setEnabled(false);
            CaptureThread capture = captureThread.getAndSet(null);
            if (capture == null) {
                startButton.setEnabled(true);
                playButton.setEnabled(hasRecording(recordedFile.get()));
                return;
            }

            capture.stop();
            try {
                capture.join(2_000);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
            if (capture.isAlive()) {
                log.warn("Capture thread did not stop within timeout");
            }

            Path newFile = capture.getOutputFile();
            Path previousFile = recordedFile.getAndSet(newFile);
            if (previousFile != null && !previousFile.equals(newFile)) {
                deleteQuietly(previousFile);
            }
            startButton.setEnabled(true);
            playButton.setEnabled(hasRecording(newFile));
        });

        playButton.addActionListener(e -> {
            Path audioFile = recordedFile.get();
            if (!hasRecording(audioFile)) {
                playButton.setEnabled(false);
                return;
            }

            AudioFormat audioFormat = buildAudioFormat();
            int sampleRate = (int) audioFormat.getSampleRate();
            long frameLength;
            try {
                frameLength = Files.size(audioFile) / audioFormat.getFrameSize();
            } catch (IOException ex) {
                log.error("Error reading recorded audio file", ex);
                playButton.setEnabled(false);
                return;
            }

            SourceDataLine sourceDataLine = null;
            AudioInputStream audioInputStream = null;
            try {
                audioInputStream = new AudioInputStream(
                        new BufferedInputStream(Files.newInputStream(audioFile)),
                        audioFormat, frameLength);
                DataLine.Info dataLineInfo = new DataLine.Info(SourceDataLine.class, audioFormat);
                sourceDataLine = (SourceDataLine) AudioSystem.getLine(dataLineInfo);
                sourceDataLine.open(audioFormat);
                sourceDataLine.start();

                playButton.setEnabled(false);
                startButton.setEnabled(false);
                SourceDataLine line = sourceDataLine;
                AudioInputStream stream = audioInputStream;
                Runnable onFinish = () -> SwingUtilities.invokeLater(() -> {
                    playButton.setEnabled(hasRecording(recordedFile.get()));
                    startButton.setEnabled(true);
                });
                new PlayThread(stream, line, onFinish).start();
                createFrequencyWorker(frequencyAnalyzer, audioFile, sampleRate).execute();
            } catch (IOException | LineUnavailableException | RuntimeException ex) {
                log.error("Error opening source data line for playback", ex);
                closePlaybackResources(sourceDataLine, audioInputStream);
                playButton.setEnabled(hasRecording(recordedFile.get()));
                startButton.setEnabled(true);
            }
        });

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                CaptureThread capture = captureThread.getAndSet(null);
                if (capture != null) {
                    capture.stop();
                }
            }
        });
    }

    @Override
    public Insets getInsets() {
        return new Insets(40, 20, 10, 20);
    }

    private static boolean hasRecording(Path audioFile) {
        if (audioFile == null) {
            return false;
        }
        try {
            return Files.isRegularFile(audioFile) && Files.size(audioFile) > 0;
        } catch (IOException ex) {
            return false;
        }
    }

    private static void deleteQuietly(Path file) {
        if (file == null) {
            return;
        }
        try {
            Files.deleteIfExists(file);
        } catch (IOException ex) {
            log.debug("Error deleting recorded audio file {}", file, ex);
        }
    }

    private static void closePlaybackResources(SourceDataLine sourceDataLine, AudioInputStream audioInputStream) {
        Quietly.close(sourceDataLine);
        Quietly.close(audioInputStream);
    }

    private static SwingWorker<Double, Void> createFrequencyWorker(
            AudioFileFrequencyAnalyzer frequencyAnalyzer, Path audioFile, int sampleRate) {
        return new SwingWorker<>() {
            @Override
            protected Double doInBackground() throws Exception {
                return frequencyAnalyzer.detectDominantFrequency(audioFile, sampleRate);
            }

            @Override
            protected void done() {
                try {
                    log.info("Freq={}", get());
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException ex) {
                    log.error("Error detecting dominant frequency", ex.getCause());
                }
            }
        };
    }

    private AudioFormat buildAudioFormat() {
        return new AudioFormat(44_100.0F, 16, 1, true, false);
    }
}

