package by.andd3dfx.capturesound.fft;

import org.junit.Test;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.closeTo;
import static org.hamcrest.Matchers.is;

public class SpectrumBucketsTest {

    @Test
    public void aggregatesIntoLogSpacedBucketsInDecibels() {
        double[] frequencies = {0, 10, 20, 30, 40};
        double[] magnitudes = {100, 2, 3, 4, 5};

        SpectrumBuckets.Data data = SpectrumBuckets.aggregate(frequencies, magnitudes, 2, 1.0);

        assertThat(data.frequencies()[0], closeTo(10.0 * Math.sqrt(2.0), 1e-9));
        assertThat(data.frequencies()[1], closeTo(10.0 * Math.sqrt(8.0), 1e-9));
        assertThat(data.magnitudes()[0], closeTo(20.0 * Math.log10(2.0), 1e-9));
        assertThat(data.magnitudes()[1], closeTo(20.0 * Math.log10(4.0), 1e-9));
    }

    @Test
    public void ignoresZeroAndNegativeFrequencyBins() {
        double[] frequencies = {0, 100, 200};
        double[] magnitudes = {1_000, 10, 100};

        SpectrumBuckets.Data data = SpectrumBuckets.aggregate(frequencies, magnitudes, 1, 1.0);

        assertThat(data.frequencies()[0], closeTo(100.0 * Math.sqrt(2.0), 1e-9));
        assertThat(data.magnitudes()[0], closeTo(20.0 * Math.log10(55.0), 1e-9));
    }

    @Test
    public void fullScaleSineReferenceProducesZeroDb() {
        double[] frequencies = {0, 1_000};
        double[] magnitudes = {0, SpectrumBuckets.FULL_SCALE_SINE_MAGNITUDE};

        SpectrumBuckets.Data data = SpectrumBuckets.aggregate(frequencies, magnitudes, 1);

        assertThat(data.frequencies()[0], closeTo(1_000.0, 1e-9));
        assertThat(data.magnitudes()[0], closeTo(0.0, 1e-9));
    }

    @Test
    public void clampsZeroMagnitudeToFloor() {
        double[] frequencies = {0, 100, 200};
        double[] magnitudes = {0, 0, 0};

        SpectrumBuckets.Data data = SpectrumBuckets.aggregate(frequencies, magnitudes, 2);

        assertThat(data.magnitudes()[0], is(SpectrumBuckets.MIN_DB));
        assertThat(data.magnitudes()[1], is(SpectrumBuckets.MIN_DB));
    }

    @Test
    public void handlesFewerBinsThanBuckets() {
        double[] frequencies = {0, 100, 200};
        double[] magnitudes = {0, 1, 2};

        SpectrumBuckets.Data data = SpectrumBuckets.aggregate(frequencies, magnitudes, 4, 1.0);

        assertThat(data.frequencies().length, is(4));
        assertThat(data.magnitudes().length, is(4));
        for (int i = 0; i < 4; i++) {
            assertThat(data.frequencies()[i] > 0, is(true));
            assertThat(Double.isFinite(data.magnitudes()[i]), is(true));
            assertThat(data.magnitudes()[i] >= SpectrumBuckets.MIN_DB, is(true));
        }
    }

    @Test
    public void handlesEmptySpectrum() {
        SpectrumBuckets.Data data = SpectrumBuckets.aggregate(new double[0], new double[0], 3);

        assertThat(data.frequencies(), is(new double[3]));
        double[] expected = {SpectrumBuckets.MIN_DB, SpectrumBuckets.MIN_DB, SpectrumBuckets.MIN_DB};
        assertThat(data.magnitudes(), is(expected));
    }
}
