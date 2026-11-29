/*
 * Copyright (c) 2014ff Thomas Feuster
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions
 * 1. Redistributions of source code must retain the above copyright
 *    notice, this list of conditions and the following disclaimer.
 * 2. Redistributions in binary form must reproduce the above copyright
 *    notice, this list of conditions and the following disclaimer in the
 *    documentation and/or other materials provided with the distribution.
 * 3. The name of the author may not be used to endorse or promote products
 *    derived from this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE AUTHOR ``AS IS'' AND ANY EXPRESS OR
 * IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED WARRANTIES
 * OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE DISCLAIMED.
 * IN NO EVENT SHALL THE AUTHOR BE LIABLE FOR ANY DIRECT, INDIRECT,
 * INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT
 * NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE,
 * DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY
 * THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
 * (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF
 * THIS SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package tf.geo.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tf.geo.LatLon;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Cache size per provider, tile corner from the name and the texts of the enums - added for GPXEditor (its plan 2a).
 */
class SrtmCacheAndNamesTest {
    @TempDir
    Path folder;

    // one point in each of 16 tiles N10E010 .. N13E013
    private List<LatLon> sixteenTiles() throws IOException {
        final List<LatLon> points = new ArrayList<>();
        for (int lat = 10; lat < 14; lat++) {
            for (int lon = 10; lon < 14; lon++) {
                final int value = lat * 100 + lon;
                SrtmTestFiles.write(folder, SrtmTile.name(new LatLon(lat + 0.5, lon + 0.5)), SrtmTestFiles.SRTM3, (row, col) -> value);
                points.add(new LatLon(lat + 0.5, lon + 0.5));
            }
        }
        return points;
    }

    private void deleteTiles() throws IOException {
        try (var files = Files.list(folder)) {
            for (Path file : files.toList()) {
                Files.delete(file);
            }
        }
    }

    @Test
    void largerCacheKeepsAllTiles() throws IOException, GeoServiceException {
        final List<LatLon> points = sixteenTiles();
        final SrtmElevationProvider provider = new SrtmElevationProvider(folder, SrtmInterpolation.NEAREST, 16);
        provider.elevations(points);
        deleteTiles();

        final List<OptionalDouble> cached = provider.elevations(points);

        assertTrue(cached.stream().allMatch(OptionalDouble::isPresent));
        assertEquals(1010, cached.get(0).getAsDouble(), 0.001);
    }

    @Test
    void defaultCacheKeepsEightTiles() throws IOException, GeoServiceException {
        final List<LatLon> points = sixteenTiles();
        final SrtmElevationProvider provider = new SrtmElevationProvider(folder, SrtmInterpolation.NEAREST);
        provider.elevations(points);
        deleteTiles();

        final long cached = provider.elevations(points).stream().filter(OptionalDouble::isPresent).count();

        assertEquals(8, cached);
    }

    @Test
    void latitudeLongitudeInvertName() {
        assertEquals(27, SrtmTile.latitude("N27E086"));
        assertEquals(86, SrtmTile.longitude("N27E086"));
        assertEquals(-33, SrtmTile.latitude("S33W071"));
        assertEquals(-71, SrtmTile.longitude("S33W071"));
        assertEquals(0, SrtmTile.latitude("N00E000"));
        assertEquals(0, SrtmTile.longitude("N00E000"));
        for (LatLon position : List.of(new LatLon(46.5, 11.3), new LatLon(-43.6, 170.1), new LatLon(-32.7, -70.0), new LatLon(46.9, -121.8))) {
            final String name = SrtmTile.name(position);
            assertEquals(Math.floor(position.latitude()), SrtmTile.latitude(name), name);
            assertEquals(Math.floor(position.longitude()), SrtmTile.longitude(name), name);
        }
    }

    @Test
    void invalidNameThrows() {
        assertThrows(IllegalArgumentException.class, () -> SrtmTile.latitude("X12Y034"));
        assertThrows(IllegalArgumentException.class, () -> SrtmTile.longitude("N12"));
    }

    @Test
    void toStringIsLabel() {
        for (SrtmInterpolation value : SrtmInterpolation.values()) {
            assertEquals(value.label(), value.toString());
        }
        for (SrtmFormat value : SrtmFormat.values()) {
            assertEquals(value.label(), value.toString());
        }
    }
}
