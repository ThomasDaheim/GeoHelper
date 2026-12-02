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
package tf.geo.map;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import tf.geo.LatLon;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MapConfigTest {
    @Test
    void oldConstructorKeepsTodaysMap() {
        final MapConfig config = new MapConfig(List.of(MapLayer.OPENSTREETMAP), new LatLon(50, 10), 5, 40, 15);
        assertEquals(List.of(), config.overlays());
        assertEquals(ZoomControl.TOP_LEFT, config.zoomControl());
        assertEquals(Set.of(MapFeature.COORDINATES), config.features());
        assertEquals(config.overlays(), MapConfig.defaults().overlays());
        assertEquals(ZoomControl.TOP_LEFT, MapConfig.defaults().zoomControl());
        assertEquals(Set.of(MapFeature.COORDINATES), MapConfig.defaults().features());
    }

    @Test
    void overlayInBaseListRejected() {
        assertThrows(IllegalArgumentException.class, () -> new MapConfig(List.of(MapLayer.RAILWAY_LINES), List.of(),
                new LatLon(50, 10), 5, 40, 15, ZoomControl.TOP_LEFT, EnumSet.noneOf(MapFeature.class)));
        assertThrows(IllegalArgumentException.class, () -> new MapConfig(List.of(MapLayer.OPENSTREETMAP), List.of(MapLayer.OPENTOPOMAP),
                new LatLon(50, 10), 5, 40, 15, ZoomControl.TOP_LEFT, EnumSet.noneOf(MapFeature.class)));
    }
}
