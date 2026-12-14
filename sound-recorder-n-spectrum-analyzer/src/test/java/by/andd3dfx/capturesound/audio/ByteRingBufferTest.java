package by.andd3dfx.capturesound.audio;

import org.junit.Test;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;

public class ByteRingBufferTest {

    @Test
    public void wrapsAroundBufferBoundary() {
        ByteRingBuffer buffer = new ByteRingBuffer(4);
        buffer.write(new byte[]{1, 2, 3});

        byte[] first = new byte[2];
        assertThat(buffer.read(first, 0, first.length), is(2));
        assertThat(first, is(new byte[]{1, 2}));

        buffer.write(new byte[]{4, 5, 6});

        byte[] second = new byte[4];
        assertThat(buffer.read(second, 0, second.length), is(4));
        assertThat(second, is(new byte[]{3, 4, 5, 6}));
        assertThat(buffer.isEmpty(), is(true));
    }

    @Test
    public void growsWhenFull() {
        ByteRingBuffer buffer = new ByteRingBuffer(2);
        buffer.write(new byte[]{1, 2, 3, 4, 5});

        byte[] result = new byte[5];
        assertThat(buffer.read(result, 0, result.length), is(5));
        assertThat(result, is(new byte[]{1, 2, 3, 4, 5}));
    }

    @Test
    public void clearDropsBufferedData() {
        ByteRingBuffer buffer = new ByteRingBuffer(4);
        buffer.write(new byte[]{1, 2, 3});
        buffer.clear();

        assertThat(buffer.size(), is(0));
        assertThat(buffer.isEmpty(), is(true));
        assertThat(buffer.read(new byte[4], 0, 4), is(0));
    }
}
