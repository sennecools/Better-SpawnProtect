package com.betterspawnprotect;

import java.util.List;
import java.util.stream.LongStream;

/** Outer faces of the inclusive block square, addressed clockwise by perimeter offset from the north-west corner. */
record BorderGeometry(double minX, double minZ, long side) {

    static final double CURTAIN_BOTTOM = -1;
    static final double CURTAIN_TOP = 5;

    record Column(long offset, double x, double z, boolean alongX) {}

    static BorderGeometry of(int centerX, int centerZ, int radius) {
        return new BorderGeometry((double) centerX - radius, (double) centerZ - radius, 2L * radius + 1);
    }

    double distance(double x, double z) {
        Column nearest = at(nearestOffset(x, z));
        return Math.hypot(nearest.x - x, nearest.z - z);
    }

    List<Column> nearestColumns(double x, double z, int width) {
        long perimeter = 4 * side;
        long count = Math.min(width, perimeter);
        long first = Math.round(nearestOffset(x, z)) - count / 2;
        return LongStream.range(first, first + count)
                .mapToObj(offset -> at(Math.floorMod(offset, perimeter) + 0.5))
                .toList();
    }

    static double shimmerHeight(long column, long wave, double margin) {
        double phase = column * 0.6180339887 + wave * 0.7548776662;
        double fraction = phase - Math.floor(phase);
        return CURTAIN_BOTTOM + margin + fraction * (CURTAIN_TOP - CURTAIN_BOTTOM - 2 * margin);
    }

    private double nearestOffset(double x, double z) {
        double west = Math.clamp(x - minX, 0.0, (double) side);
        double north = Math.clamp(z - minZ, 0.0, (double) side);
        double east = side - west;
        double south = side - north;
        double nearest = Math.min(Math.min(west, east), Math.min(north, south));
        if (nearest == north) {
            return west;
        }
        if (nearest == east) {
            return side + north;
        }
        if (nearest == south) {
            return 2 * side + east;
        }
        return 3 * side + south;
    }

    private Column at(double offset) {
        int edge = (int) Math.min(3, Math.floor(offset / side));
        double along = offset - edge * (double) side;
        long column = (long) Math.floor(offset);
        return switch (edge) {
            case 0 -> new Column(column, minX + along, minZ, true);
            case 1 -> new Column(column, minX + side, minZ + along, false);
            case 2 -> new Column(column, minX + side - along, minZ + side, true);
            default -> new Column(column, minX, minZ + side - along, false);
        };
    }
}
