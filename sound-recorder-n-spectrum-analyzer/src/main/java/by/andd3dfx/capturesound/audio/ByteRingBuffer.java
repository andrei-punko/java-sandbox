package by.andd3dfx.capturesound.audio;

/**
 * Thread-safe growable ring buffer for PCM bytes.
 */
final class ByteRingBuffer {

    private static final int INITIAL_CAPACITY = 16 * 1024;

    private byte[] buffer;
    private int head;
    private int size;

    ByteRingBuffer() {
        this(INITIAL_CAPACITY);
    }

    ByteRingBuffer(int initialCapacity) {
        if (initialCapacity <= 0) {
            throw new IllegalArgumentException("initialCapacity must be positive");
        }
        this.buffer = new byte[initialCapacity];
    }

    synchronized void write(byte[] data) {
        write(data, 0, data.length);
    }

    synchronized void write(byte[] data, int offset, int length) {
        if (length == 0) {
            return;
        }
        ensureCapacity(size + length);
        int tail = (head + size) % buffer.length;
        int first = Math.min(length, buffer.length - tail);
        System.arraycopy(data, offset, buffer, tail, first);
        int remaining = length - first;
        if (remaining > 0) {
            System.arraycopy(data, offset + first, buffer, 0, remaining);
        }
        size += length;
    }

    synchronized int read(byte[] destination, int offset, int maxLength) {
        int toRead = Math.min(maxLength, size);
        if (toRead == 0) {
            return 0;
        }
        int first = Math.min(toRead, buffer.length - head);
        System.arraycopy(buffer, head, destination, offset, first);
        int remaining = toRead - first;
        if (remaining > 0) {
            System.arraycopy(buffer, 0, destination, offset + first, remaining);
        }
        head = (head + toRead) % buffer.length;
        size -= toRead;
        return toRead;
    }

    synchronized boolean isEmpty() {
        return size == 0;
    }

    synchronized int size() {
        return size;
    }

    synchronized void clear() {
        head = 0;
        size = 0;
    }

    private void ensureCapacity(int required) {
        if (required <= buffer.length) {
            return;
        }
        byte[] newBuffer = new byte[Math.max(required, buffer.length * 2)];
        if (size > 0) {
            int first = Math.min(size, buffer.length - head);
            System.arraycopy(buffer, head, newBuffer, 0, first);
            int remaining = size - first;
            if (remaining > 0) {
                System.arraycopy(buffer, 0, newBuffer, first, remaining);
            }
        }
        buffer = newBuffer;
        head = 0;
    }
}
