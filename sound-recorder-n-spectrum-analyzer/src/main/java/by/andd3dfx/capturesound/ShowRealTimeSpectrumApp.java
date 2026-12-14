package by.andd3dfx.capturesound;

import by.andd3dfx.capturesound.audio.PcmFramer;
import by.andd3dfx.capturesound.dto.FrequencyInfoContainer;
import by.andd3dfx.capturesound.fft.FrequencyScanner;
import by.andd3dfx.capturesound.fft.SpectrumBuckets;
import org.knowm.xchart.QuickChart;
import org.knowm.xchart.SwingWrapper;
import org.knowm.xchart.XYChart;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.TargetDataLine;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Application that shows real-time spectrum of sound
 *
 * @see <a href="https://youtu.be/OfHj-EmXh2k">Youtube video</a> with project description
 */
public class ShowRealTimeSpectrumApp {

    private final static int BUCKETS_AMOUNT = 1_000;

    public static void main(String[] args) throws LineUnavailableException {
        FrequencyScanner frequencyScanner = new FrequencyScanner();
        AudioFormat audioFormat = buildAudioFormat();
        DataLine.Info dataLineInfo = new DataLine.Info(TargetDataLine.class, audioFormat);

        TargetDataLine targetDataLine = (TargetDataLine) AudioSystem.getLine(dataLineInfo);
        targetDataLine.open(audioFormat);

        ChartContainer chartContainer = new ChartContainer();
        JFrame chartFrame = chartContainer.show();
        chartFrame.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);

        AtomicBoolean capturing = new AtomicBoolean(true);
        chartFrame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                capturing.set(false);
                targetDataLine.stop();
            }
        });

        PcmFramer framer = new PcmFramer();
        byte[] tempBuffer = new byte[10_000];
        try {
            targetDataLine.start();
            while (capturing.get()) {
                int count = targetDataLine.read(tempBuffer, 0, tempBuffer.length);
                if (count <= 0) {
                    continue;
                }
                for (short[] frame : framer.accept(tempBuffer, 0, count)) {
                    FrequencyInfoContainer frequencyInfoContainer =
                            frequencyScanner.extractFrequencyInfo(frame, (int) audioFormat.getSampleRate());
                    SpectrumBuckets.Data data = SpectrumBuckets.aggregate(
                            frequencyInfoContainer.frequencies(),
                            frequencyInfoContainer.magnitudes(),
                            BUCKETS_AMOUNT);

                    var maxFrequency = frequencyInfoContainer.maxFrequency();
                    String title = String.format("%1$.0f Hz", maxFrequency);

                    chartContainer.update(data.frequencies(), data.magnitudes(), title);
                }
            }
        } finally {
            targetDataLine.stop();
            targetDataLine.close();
        }
    }

    private static AudioFormat buildAudioFormat() {
        return new AudioFormat(44_100.0F, 16, 1, true, false);
    }

    static class ChartContainer {
        private XYChart chart;
        private SwingWrapper<XYChart> chartSwingWrapper;
        private final String SERIES_NAME = "M(f)";

        public ChartContainer() {
            chart = QuickChart.getChart("XChart Real-time Demo", "frequency", "magnitude, dB",
                    SERIES_NAME, new double[]{1}, new double[]{1});
            chart.getStyler().setXAxisLogarithmic(true);
        }

        public JFrame show() {
            chartSwingWrapper = new SwingWrapper<>(chart);
            return chartSwingWrapper.displayChart();
        }

        public void update(double[] xData, double[] yData, String title) {
            double[] xSnapshot = xData.clone();
            double[] ySnapshot = yData.clone();
            SwingUtilities.invokeLater(() -> {
                chart.updateXYSeries(SERIES_NAME, xSnapshot, ySnapshot, null);
                chart.setTitle(title);
                chartSwingWrapper.repaintChart();
            });
        }
    }
}
