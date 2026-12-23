package com.betterspawnprotect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;

class BorderGeometryTest {

    private static final double EPSILON = 1e-9;
    private final BorderGeometry border = BorderGeometry.of(0, 0, 150);

    @Test
    void facesEncloseInclusiveBlocks() {
        assertEquals(0, border.distance(-150, 0.5), EPSILON);
        assertEquals(0, border.distance(151, 0.5), EPSILON);
        assertEquals(0, border.distance(0.5, -150), EPSILON);
        assertEquals(0, border.distance(0.5, 151), EPSILON);
        assertEquals(150.5, border.distance(0.5, 0.5), EPSILON);
    }

    @Test
    void measuresFromBothSidesOfEveryFace() {
        assertEquals(4, border.distance(-146, 20), EPSILON);
        assertEquals(4, border.distance(-154, 20), EPSILON);
        assertEquals(4, border.distance(147, 20), EPSILON);
        assertEquals(4, border.distance(155, 20), EPSILON);
        assertEquals(4, border.distance(20, -146), EPSILON);
        assertEquals(4, border.distance(20, -154), EPSILON);
        assertEquals(4, border.distance(20, 147), EPSILON);
        assertEquals(4, border.distance(20, 155), EPSILON);
    }

    @Test
    void edgesEndAtTheCorners() {
        assertEquals(5, border.distance(154, 155), EPSILON);
        assertEquals(5, border.distance(-153, -154), EPSILON);
        assertEquals(100, border.distance(-150, 251), EPSILON);
    }

    @Test
    void segmentIsCentredOnNearestFace() {
        List<BorderGeometry.Column> columns = border.nearestColumns(148, 10, 16);
        assertEquals(16, columns.size());
        assertTrue(columns.stream().allMatch(column -> column.x() == 151 && !column.alongX()));
        assertEquals(2.5, columns.getFirst().z(), EPSILON);
        assertEquals(17.5, columns.getLast().z(), EPSILON);
    }

    @Test
    void segmentWrapsAroundEveryCorner() {
        double[][] corners = {{-150, -150}, {151, -150}, {151, 151}, {-150, 151}};
        for (double[] corner : corners) {
            List<BorderGeometry.Column> columns = border.nearestColumns(corner[0], corner[1], 16);
            assertEquals(8, columns.stream().filter(BorderGeometry.Column::alongX).count());
            assertTrue(columns.stream()
                    .allMatch(column -> Math.hypot(column.x() - corner[0], column.z() - corner[1]) <= 7.5 + EPSILON));
        }
    }

    @Test
    void tinyZoneNeverRepeatsColumns() {
        List<BorderGeometry.Column> columns = BorderGeometry.of(-5, 7, 0).nearestColumns(-4.5, 7.5, 16);
        assertEquals(4, columns.size());
        assertEquals(4, new HashSet<>(columns).size());
    }

    @Test
    void extremeCoordinatesDoNotOverflow() {
        BorderGeometry extreme = BorderGeometry.of(Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MAX_VALUE);
        assertEquals(0, extreme.distance(0, 0), EPSILON);
        assertEquals(3, extreme.distance(-3, 0), EPSILON);
    }

    @Test
    void shimmerCoversCurtainHeightWithinItsMargin() {
        double lowest = Double.POSITIVE_INFINITY;
        double highest = Double.NEGATIVE_INFINITY;
        for (long wave = 0; wave < 200; wave++) {
            double height = BorderGeometry.shimmerHeight(42, wave, 0.45);
            lowest = Math.min(lowest, height);
            highest = Math.max(highest, height);
        }
        assertTrue(lowest >= -0.55 && lowest < -0.4);
        assertTrue(highest <= 4.55 && highest > 4.4);
    }
}
