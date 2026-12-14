package by.andd3dfx.capturesound.fft;

import org.junit.Test;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.closeTo;
import static org.hamcrest.Matchers.is;

public class SpectrumBucketsTest {

    @Test
    public void aggregatesBinsNotDivisibleByBucketCount() {
        double[] frequencies = {0, 10, 20, 30, 40};
        double[] magnitudes = {1, 2, 3, 4, 5};

        SpectrumBuckets.Data data = SpectrumBuckets.aggregate(frequencies, magnitudes, 2);

        assertThat(data.frequencies(), is(new double[]{10, 30}));
        assertThat(data.magnitudes()[0], closeTo(1.5, 1e-9));
        assertThat(data.magnitudes()[1], closeTo(4.0, 1e-9));
    }

    @Test
    public void handlesFewerBinsThanBuckets() {
        double[] frequencies = {100, 200};
        double[] magnitudes = {0.5, 1.5};

        SpectrumBuckets.Data data = SpectrumBuckets.aggregate(frequencies, magnitudes, 4);

        assertThat(data.frequencies().length, is(4));
        assertThat(data.magnitudes().length, is(4));
        for (int i = 0; i < 4; i++) {
            boolean firstBin = data.frequencies()[i] == 100 && data.magnitudes()[i] == 0.5;
            boolean secondBin = data.frequencies()[i] == 200 && data.magnitudes()[i] == 1.5;
            assertThat(firstBin || secondBin, is(true));
        }
    }

    @Test
    public void handlesEmptySpectrum() {
        SpectrumBuckets.Data data = SpectrumBuckets.aggregate(new double[0], new double[0], 3);

        assertThat(data.frequencies(), is(new double[3]));
        assertThat(data.magnitudes(), is(new double[3]));
    }
}
