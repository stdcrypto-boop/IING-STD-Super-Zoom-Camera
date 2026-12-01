package id.std.superzoom;

final class ZoomPolicy {
    static final int STEPS = 1000;
    static final float DISPLAY_MAX = 50f;
    private static final float HAL_LIMIT = 10f;

    private ZoomPolicy() {}

    static float upper(float min, float cameraMax) {
        return Math.max(min, Math.min(cameraMax, HAL_LIMIT));
    }

    static float clamp(float ratio, float min, float max) {
        if (Float.isNaN(ratio)) return min;
        return Math.max(min, Math.min(max, ratio));
    }

    static float halTarget(float ratio, float min, float halMax) {
        return clamp(ratio, min, halMax);
    }

    static float extraScale(float requested, float applied, float halMax) {
        if (requested <= halMax || applied + 0.001f < halMax) return 1f;
        return Math.max(1f, clamp(requested, halMax, DISPLAY_MAX) / applied);
    }

    static float sourceCoordinate(float displayed, int size, float scale) {
        float middle = size / 2f;
        return middle + (displayed - middle) / scale;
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
