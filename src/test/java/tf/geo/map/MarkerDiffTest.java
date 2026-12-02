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

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tf.geo.LatLon;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MarkerDiffTest {
    private static MapMarker marker(String id, double lat) {
        return new MapMarker(id, new LatLon(lat, 11), id, MarkerColor.BLUE, false);
    }

    @Test
    void nothingChanged() {
        assertTrue(MarkerDiff.between(Map.of("a", marker("a", 46)), List.of(marker("a", 46))).isEmpty());
    }

    @Test
    void movedAndNewMarkersAreChanged() {
        final MarkerDiff diff = MarkerDiff.between(Map.of("a", marker("a", 46)), List.of(marker("a", 47), marker("b", 48)));
        assertEquals(List.of(marker("a", 47), marker("b", 48)), diff.changed());
        assertEquals(List.of(), diff.removed());
    }

    @Test
    void missingMarkersAreRemoved() {
        final MarkerDiff diff = MarkerDiff.between(Map.of("a", marker("a", 46), "b", marker("b", 47)), List.of(marker("b", 47)));
        assertEquals(List.of("a"), diff.removed());
        assertEquals(List.of(), diff.changed());
    }

    @Test
    void changedOptionsAreChanges() {
        final MapMarker plain = new MapMarker("a", new LatLon(46, 11), "a", MarkerColor.BLUE, MarkerOptions.FIXED);
        final MapMarker highlighted = new MapMarker("a", new LatLon(46, 11), "a", MarkerColor.BLUE, MarkerOptions.FIXED.withHighlighted(true));
        assertEquals(List.of(highlighted), MarkerDiff.between(Map.of("a", plain), List.of(highlighted)).changed());
    }

    @Test
    void duplicateIdsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> MarkerDiff.between(Map.of(), List.of(marker("a", 46), marker("a", 47))));
    }
}