package id.std.superzoom;

final class ZoomPolicy {
    static final int STEPS = 1000;
    private static final float LIMIT = 8f;

    private ZoomPolicy() {}

    static float upper(float min, float cameraMax) {
        return Math.max(min, Math.min(cameraMax, LIMIT));
    }

    static float clamp(float ratio, float min, float max) {
        if (Float.isNaN(ratio)) return min;
        return Math.max(min, Math.min(max, ratio));
    }

    static float ratio(int progress, float min, float max) {
        if (progress <= 0 || max <= min) return min;
        if (progress >= STEPS) return max;
        return (float) (min * Math.pow(max / min, (double) progress / STEPS));
    }

    static int progress(float ratio, float min, float max) {
        if (max <= min) return 0;
        return (int) Math.round(STEPS * Math.log(clamp(ratio, min, max) / min) / Math.log(max / min));
    }
}
