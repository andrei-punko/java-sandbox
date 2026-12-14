package by.andd3dfx.capturesound.fft;

import java.util.Arrays;

/**
 * Aggregates linear FFT bins into log-spaced display buckets and converts
 * magnitudes to decibels relative to a reference magnitude.
 */
public final class SpectrumBuckets {

    public static final double MIN_DB = -120.0;
    public static final double FULL_SCALE_SINE_MAGNITUDE = Short.MAX_VALUE / 2.0;

    private SpectrumBuckets() {
    }

    public record Data(double[] frequencies, double[] magnitudes) {
    }

    public static Data aggregate(double[] frequencies, double[] magnitudes, int bucketCount) {
        return aggregate(frequencies, magnitudes, bucketCount, FULL_SCALE_SINE_MAGNITUDE);
    }

    public static Data aggregate(double[] frequencies, double[] magnitudes, int bucketCount,
                                 double referenceMagnitude) {
        if (frequencies.length != magnitudes.length) {
            throw new IllegalArgumentException("frequencies and magnitudes must have the same length");
        }
        if (bucketCount <= 0) {
            throw new IllegalArgumentException("bucketCount must be positive");
        }
        if (!(referenceMagnitude > 0) || Double.isInfinite(referenceMagnitude)) {
            throw new IllegalArgumentException("referenceMagnitude must be positive and finite");
        }

        double[] xData = new double[bucketCount];
        double[] yData = new double[bucketCount];
        int bins = magnitudes.length;
        if (bins == 0) {
            Arrays.fill(yData, MIN_DB);
            return new Data(xData, yData);
        }

        int firstPositive = 0;
        while (firstPositive < bins && frequencies[firstPositive] <= 0) {
            firstPositive++;
        }
        if (firstPositive >= bins) {
            Arrays.fill(yData, MIN_DB);
            return new Data(xData, yData);
        }

        double minFrequency = frequencies[firstPositive];
        double maxFrequency = frequencies[bins - 1];
        if (maxFrequency <= minFrequency) {
            double sum = 0;
            for (int i = firstPositive; i < bins; i++) {
                sum += magnitudes[i];
            }
            double decibels = toDecibels(sum / (bins - firstPositive), referenceMagnitude);
            for (int bucket = 0; bucket < bucketCount; bucket++) {
                xData[bucket] = minFrequency;
                yData[bucket] = decibels;
            }
            return new Data(xData, yData);
        }

        double logRange = Math.log(maxFrequency / minFrequency);
        for (int bucket = 0; bucket < bucketCount; bucket++) {
            double startRatio = Math.exp(logRange * bucket / bucketCount);
            double endRatio = Math.exp(logRange * (bucket + 1) / bucketCount);
            double startFrequency = minFrequency * startRatio;
            double endFrequency = minFrequency * endRatio;
            double centerFrequency = minFrequency * Math.sqrt(startRatio * endRatio);

            int startIndex = lowerBound(frequencies, startFrequency, firstPositive, bins);
            int endIndex = bucket == bucketCount - 1
                    ? bins
                    : lowerBound(frequencies, endFrequency, startIndex, bins);

            double magnitude;
            if (startIndex < endIndex) {
                double sum = 0;
                for (int i = startIndex; i < endIndex; i++) {
                    sum += magnitudes[i];
                }
                magnitude = sum / (endIndex - startIndex);
            } else {
                int nearest = nearestIndex(frequencies, centerFrequency, firstPositive, bins - 1);
                magnitude = magnitudes[nearest];
            }
            xData[bucket] = centerFrequency;
            yData[bucket] = toDecibels(magnitude, referenceMagnitude);
        }
        return new Data(xData, yData);
    }

    private static double toDecibels(double magnitude, double referenceMagnitude) {
        if (!(magnitude > 0)) {
            return MIN_DB;
        }
        return Math.max(MIN_DB, 20.0 * Math.log10(magnitude / referenceMagnitude));
    }

    private static int lowerBound(double[] values, double target, int from, int to) {
        int low = from;
        int high = to;
        while (low < high) {
            int mid = (low + high) >>> 1;
            if (values[mid] < target) {
                low = mid + 1;
            } else {
                high = mid;
            }
        }
        return low;
    }

    private static int nearestIndex(double[] values, double target, int from, int toInclusive) {
        int index = lowerBound(values, target, from, toInclusive + 1);
        if (index > toInclusive) {
            return toInclusive;
        }
        if (index == from) {
            return from;
        }
        return target - values[index - 1] <= values[index] - target ? index - 1 : index;
    }
}
