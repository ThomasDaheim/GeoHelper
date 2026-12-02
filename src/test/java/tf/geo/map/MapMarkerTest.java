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

import org.junit.jupiter.api.Test;
import tf.geo.LatLon;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MapMarkerTest {
    private static final LatLon POSITION = new LatLon(46.5, 11.5);

    @Test
    void legacyConstructorKeepsGeoTaggerBehaviour() {
        final MapMarker selected = new MapMarker("a", POSITION, "a.jpg", MarkerColor.RED, true);
        assertEquals(MarkerColor.RED, selected.color());
        assertEquals(MarkerColor.RED, selected.icon());
        assertFalse(selected.options().clustered());
        assertTrue(selected.options().draggable());
        assertTrue(selected.options().clickable());
        assertEquals(1000, selected.options().zIndexOffset());
        assertNull(selected.options().label());
        assertFalse(selected.options().highlighted());
        assertNull(selected.options().linePoint());
        // GeoTagger's MapMarkersTest reads it
        assertTrue(selected.selected());

        final MapMarker other = new MapMarker("b", POSITION, "b.jpg", MarkerColor.BLUE, false);
        assertTrue(other.options().clustered());
        assertFalse(other.options().draggable());
        assertTrue(other.options().clickable());
        assertEquals(0, other.options().zIndexOffset());
        assertFalse(other.selected());
        // GeoTagger compares markers built the old way
        assertEquals(new MapMarker("b", POSITION, "b.jpg", MarkerColor.BLUE, false), other);
    }

    @Test
    void colorIsNullForPng() {
        final MapMarker marker = new MapMarker("a", POSITION, "", new PngIcon("p", "AAAA", 24, 24, 12, 13), MarkerOptions.FIXED);
        assertNull(marker.color());
    }

    @Test
    void pngNeedsName() {
        assertThrows(IllegalArgumentException.class, () -> new PngIcon("", "AAAA", 24, 24, 12, 13));
    }

    @Test
    void fixedOptionsWithers() {
        final MarkerOptions options = MarkerOptions.FIXED.withDraggable(true).withClickable(true).withZIndexOffset(2000)
                .withLabel("W1").withHighlighted(true).withLinePoint(new LinePoint("t", 0, 3)).withClustered(true);
        assertEquals(new MarkerOptions(true, true, true, 2000, "W1", true, new LinePoint("t", 0, 3)), options);
        assertEquals(new MarkerOptions(false, false, false, 0, null, false, null), MarkerOptions.FIXED);
    }
}
