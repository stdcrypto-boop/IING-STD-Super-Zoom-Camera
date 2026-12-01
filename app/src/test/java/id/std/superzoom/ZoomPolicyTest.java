package id.std.superzoom;

import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class ZoomPolicyTest {
    @Test public void capsZoomAtCameraOrAppLimit() {
        assertEquals(4f, ZoomPolicy.upper(0.6f, 4f), 0f);
        assertEquals(8f, ZoomPolicy.upper(1f, 30f), 0f);
        assertEquals(9f, ZoomPolicy.upper(9f, 10f), 0f);
    }

    @Test public void sliderRoundTripsEveryPositionAndIsMonotonic() {
        float previous = 0f;
        for (int step = 0; step <= ZoomPolicy.STEPS; step++) {
            float zoom = ZoomPolicy.ratio(step, 0.6f, 8f);
            assertTrue(zoom > previous);
            assertEquals(step, ZoomPolicy.progress(zoom, 0.6f, 8f));
            previous = zoom;
        }
    }

    @Test public void fixedLensAndInvalidInputStayInRange() {
        assertEquals(1f, ZoomPolicy.ratio(500, 1f, 1f), 0f);
        assertEquals(0, ZoomPolicy.progress(2f, 1f, 1f));
        assertEquals(0.6f, ZoomPolicy.clamp(Float.NaN, 0.6f, 4f), 0f);
        assertEquals(4f, ZoomPolicy.clamp(Float.POSITIVE_INFINITY, 0.6f, 4f), 0f);
    }
}
