package task4;

public final class CpuBoundWorkload {
    private CpuBoundWorkload() {
    }

    public static long compute(int iterations) {
        long state = 0x9E3779B97F4A7C15L;
        for (int i = 0; i < iterations; i++) {
            state ^= state << 13;
            state ^= state >>> 7;
            state ^= state << 17;
            state += i * 0x2545F4914F6CDD1DL;
        }
        return state;
    }
}
