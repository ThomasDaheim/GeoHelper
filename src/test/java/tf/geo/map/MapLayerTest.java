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
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MapLayerTest {
    // jsCode() as without the test setting tf.geo.map.offlineTiles of build.gradle
    private static String onlineJsCode(MapLayer layer) {
        final String old = System.getProperty(MapLayer.OFFLINE_TILES_PROPERTY);
        System.clearProperty(MapLayer.OFFLINE_TILES_PROPERTY);
        try {
            return layer.jsCode();
        } finally {
            if (old != null) {
                System.setProperty(MapLayer.OFFLINE_TILES_PROPERTY, old);
            }
        }
    }

    @Test
    void openStreetMapNeedsNoKey() {
        assertFalse(MapLayer.OPENSTREETMAP.needsApiKey());
        assertTrue(onlineJsCode(MapLayer.OPENSTREETMAP).startsWith("new L.TileLayer(\"http://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png\""));
        assertEquals(MapLayer.OPENSTREETMAP, MapLayer.withoutApiKey().get(0));
        assertTrue(MapLayer.withoutApiKey().stream().noneMatch(MapLayer::needsApiKey));
    }

    @Test
    void keyIsAppendedToTheUrl() {
        final MapLayer mapbox = MapLayer.MAPBOX.withApiKey("abc");
        assertTrue(onlineJsCode(mapbox).contains("access_token=abc\""));
        assertTrue(mapbox.jsCode().contains("tileSize: 512"));
    }

    @Test
    void bingUsesQuadKeys() {
        assertTrue(MapLayer.BING.jsCode().startsWith("new L.TileLayer.QuadKeyTileLayer("));
    }

    @Test
    void overlayHasTypeAndZIndexInJs() {
        assertEquals(MapLayer.LayerType.OVERLAY, MapLayer.RAILWAY_LINES.type());
        assertEquals(99, MapLayer.RAILWAY_LINES.zIndex());
        assertTrue(MapLayer.RAILWAY_LINES.jsCode().contains("zIndex: 99"), MapLayer.RAILWAY_LINES.jsCode());
    }

    @Test
    void baseLayerJsWithoutZIndex() {
        assertFalse(MapLayer.OPENSTREETMAP.jsCode().contains("zIndex"));
    }

    @Test
    void oldConstructorIsBase() {
        final MapLayer layer = new MapLayer("x", "https://example.org/{z}/{x}/{y}.png", "", 0, 18, "", MapLayer.TileLayerClass.STANDARD);
        assertEquals(MapLayer.LayerType.BASE, layer.type());
        assertEquals(0, layer.zIndex());
        assertEquals(MapLayer.LayerType.BASE, MapLayer.OPENSTREETMAP.type());
    }

    @Test
    void withApiKeyKeepsTypeAndZIndex() {
        final MapLayer overlay = new MapLayer("o", "https://example.org/{z}/{x}/{y}.png?key=", "", 0, 18, "",
                MapLayer.TileLayerClass.STANDARD, MapLayer.LayerType.OVERLAY, 95).withApiKey("k");
        assertEquals(MapLayer.LayerType.OVERLAY, overlay.type());
        assertEquals(95, overlay.zIndex());
        assertEquals("k", overlay.apiKey());
    }

    @Test
    void offlineTilesReplaceUrl() {
        final String old = System.getProperty(MapLayer.OFFLINE_TILES_PROPERTY);
        try {
            System.setProperty(MapLayer.OFFLINE_TILES_PROPERTY, "true");
            final String offline = MapLayer.MAPBOX.withApiKey("secret").jsCode();
            assertTrue(offline.contains("data:image/png;base64,"), offline);
            assertFalse(offline.contains("mapbox.com"), offline);
            assertFalse(offline.contains("secret"), offline);

            assertTrue(onlineJsCode(MapLayer.OPENSTREETMAP).contains("openstreetmap.org"));
        } finally {
            if (old == null) {
                System.clearProperty(MapLayer.OFFLINE_TILES_PROPERTY);
            } else {
                System.setProperty(MapLayer.OFFLINE_TILES_PROPERTY, old);
            }
        }
    }

    private static void assertLayer(MapLayer layer, String name, String url, int minZoom, int maxZoom, String attribution,
            MapLayer.LayerType type, int zIndex) {
        assertEquals(name, layer.name());
        assertEquals(url, layer.url(), name);
        assertEquals("", layer.apiKey(), name);
        assertEquals(minZoom, layer.minZoom(), name);
        assertEquals(maxZoom, layer.maxZoom(), name);
        assertEquals(attribution, layer.attribution(), name);
        assertEquals(type, layer.type(), name);
        assertEquals(zIndex, layer.zIndex(), name);
        assertEquals(MapLayer.TileLayerClass.STANDARD, layer.tileLayerClass(), name);
    }

    @Test
    void catalogMatchesGpxEditor() {
        final String waymarked = "&copy; http://waymarkedtrails.org, Sarah Hoffmann (CC-BY-SA)";
        assertLayer(MapLayer.ES_TOPOIGN, "ES: Topo (IGN)",
                "http://www.ign.es/wmts/mapa-raster?service=WMTS&request=GetTile&version=1.0.0&format=image/jpeg&layer=MTN&tilematrixset=GoogleMapsCompatible&style=default&tilematrix={z}&tilerow={y}&tilecol={x}",
                0, 18, "Map data: &copy; IGN.es", MapLayer.LayerType.BASE, 0);
        assertLayer(MapLayer.HIKE_BIKE_MAP, "Hike & Bike Map", "http://{s}.tiles.wmflabs.org/hikebike/{z}/{x}/{y}.png", 0, 18,
                "&copy; HikeBikeMap.org, Map data &copy; OpenStreetMap and contributors", MapLayer.LayerType.BASE, 0);
        assertLayer(MapLayer.MTB_MAP, "MTB Map", "http://tile.mtbmap.cz/mtbmap_tiles/{z}/{x}/{y}.png", 0, 18,
                "&copy; OpenStreetMap and USGS", MapLayer.LayerType.BASE, 0);
        assertLayer(MapLayer.CONTOUR_LINES, "Contour Lines",
                "https://maps.heigit.org/openmapsurfer/tiles/asterc/webmercator/{z}/{x}/{y}.png", 0, 18,
                "Imagery from GIScience Research Group @ University of Heidelberg | Map data ASTER GDEM", MapLayer.LayerType.OVERLAY, 90);
        assertLayer(MapLayer.HILL_SHADING, "Hill Shading", "https://tiles.wmflabs.org/hillshading/{z}/{x}/{y}.png", 0, 18,
                "&copy; OpenStreetMap", MapLayer.LayerType.OVERLAY, 91);
        assertLayer(MapLayer.HIKING_TRAILS, "Hiking Trails", "https://tile.waymarkedtrails.org/hiking/{z}/{x}/{y}.png", 0, 18,
                waymarked, MapLayer.LayerType.OVERLAY, 100);
        assertLayer(MapLayer.CYCLING_TRAILS, "Cycling Trails", "https://tile.waymarkedtrails.org/cycling/{z}/{x}/{y}.png", 0, 18,
                waymarked, MapLayer.LayerType.OVERLAY, 101);
        assertLayer(MapLayer.MTB_TRAILS, "MTB Trails", "https://tile.waymarkedtrails.org/mtb/{z}/{x}/{y}.png", 0, 18,
                waymarked, MapLayer.LayerType.OVERLAY, 102);
        assertLayer(MapLayer.SLOPE_TRAILS, "Slopes", "https://tile.waymarkedtrails.org/slopes/{z}/{x}/{y}.png", 0, 18,
                waymarked, MapLayer.LayerType.OVERLAY, 103);
        assertLayer(MapLayer.RAILWAY_LINES, "Railways", "https://{s}.tiles.openrailwaymap.org/standard/{z}/{x}/{y}.png", 0, 18,
                "Map data: &copy; OpenStreetMap contributors | Map style: &copy; OpenRailwayMap (CC-BY-SA)", MapLayer.LayerType.OVERLAY, 99);
    }

    @Test
    void withoutApiKeyUnchanged() {
        assertEquals(List.of("OpenStreetMap", "OpenTopoMap", "Satellite Esri", "Google Terrain", "Google Hybrid", "Google Aerial",
                "Google Roadmap", "Bing Maps", "Bing Aerial", "DE: TopPlusOpen"),
                MapLayer.withoutApiKey().stream().map(MapLayer::name).toList());
    }
}