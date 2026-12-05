package com.rural.tourism.common;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GeoUtilTest {

    @Test
    void distanceKm_samePoint_returnsZero() {
        double dist = GeoUtil.distanceKm(30.259244, 120.129021, 30.259244, 120.129021);
        assertEquals(0.0, dist);
    }

    @Test
    void distanceKm_knownSpots_isSymmetricAndAccurate() {
        double centerLat = 30.259244;
        double centerLng = 120.129021;
        double spot1Lat = 30.289500;
        double spot1Lng = 120.068200;

        double forward = GeoUtil.distanceKm(centerLat, centerLng, spot1Lat, spot1Lng);
        double reverse = GeoUtil.distanceKm(spot1Lat, spot1Lng, centerLat, centerLng);

        assertEquals(forward, reverse);
        assertTrue(forward > 6.0 && forward < 7.5, "实际距离约 6.7km，当前计算: " + forward);
    }

    @Test
    void distanceKm_equatorOneDegreeLongitude_matchesEarthArc() {
        double dist = GeoUtil.distanceKm(0.0, 0.0, 0.0, 1.0);
        assertTrue(dist >= 111.0 && dist <= 111.4, "赤道经度相差1度约111.19km，当前计算: " + dist);
    }
}
