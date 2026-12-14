package by.andd3dfx.capturesound.fft;

/**
 * Aggregates FFT bins into a fixed number of display buckets, safely handling bin counts
 * that are not divisible by the bucket count and cases with fewer bins than buckets.
 */
public final class SpectrumBuckets {

    private SpectrumBuckets() {
    }

    public record Data(double[] frequencies, double[] magnitudes) {
    }

    public static Data aggregate(double[] frequencies, double[] magnitudes, int bucketCount) {
        if (frequencies.length != magnitudes.length) {
            throw new IllegalArgumentException("frequencies and magnitudes must have the same length");
        }
        if (bucketCount <= 0) {
            throw new IllegalArgumentException("bucketCount must be positive");
        }

        double[] xData = new double[bucketCount];
        double[] yData = new double[bucketCount];
        int bins = magnitudes.length;
        if (bins == 0) {
            return new Data(xData, yData);
        }

        if (bins < bucketCount) {
            for (int bucket = 0; bucket < bucketCount; bucket++) {
                int index = Math.min(bins - 1, (int) ((bucket + 0.5) * bins / bucketCount));
                xData[bucket] = frequencies[index];
                yData[bucket] = magnitudes[index];
            }
            return new Data(xData, yData);
        }

        for (int bucket = 0; bucket < bucketCount; bucket++) {
            int start = (int) ((long) bucket * bins / bucketCount);
            int end = (int) ((long) (bucket + 1) * bins / bucketCount);
            double sum = 0;
            for (int i = start; i < end; i++) {
                sum += magnitudes[i];
            }
            xData[bucket] = frequencies[(start + end) / 2];
            yData[bucket] = sum / (end - start);
        }
        return new Data(xData, yData);
    }
}
