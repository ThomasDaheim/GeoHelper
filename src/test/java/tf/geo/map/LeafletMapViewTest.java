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

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import javafx.scene.Scene;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.web.WebView;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import tf.geo.LatLon;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static tf.geo.map.FxTestSupport.js;

class LeafletMapViewTest {
    @BeforeAll
    static void fx() {
        FxTestSupport.startFx();
    }

    private static MapMarker marker(String id, double lat, boolean selected) {
        return new MapMarker(id, new LatLon(lat, 11.5), id, MarkerColor.BLUE, selected);
    }

    private static int number(Object value) {
        return ((Number) value).intValue();
    }

    @Test
    void mapBecomesReadyWithClusterSupport() {
        final LeafletMapView map = FxTestSupport.readyMap();
        assertTrue(map.isReady());
        assertEquals("function", js(map, "typeof L.markerClusterGroup"));
        assertEquals("object", js(map, "typeof blueIcon"));
    }

    @Test
    void markersAreClusteredUnlessSelected() {
        final LeafletMapView map = FxTestSupport.readyMap();
        FxTestSupport.onFx(() -> {
            map.showMarkers(List.of(marker("a", 46, false), marker("b", 46.1, false), marker("c", 46.2, true)));
            return null;
        });
        assertEquals(3, number(js(map, "geoMarkerCount()")));
        assertEquals(2, number(js(map, "geoClusteredCount()")));
        assertEquals(Boolean.TRUE, js(map, "geoMarkers['c'].options.draggable"));
    }

    @Test
    void showMarkersReplacesOnlyWhatChanged() {
        final LeafletMapView map = FxTestSupport.readyMap();
        FxTestSupport.onFx(() -> {
            map.showMarkers(List.of(marker("a", 46, false), marker("b", 47, false)));
            return null;
        });
        FxTestSupport.onFx(() -> {
            map.showMarkers(List.of(marker("a", 48, false), marker("c", 49, false)));
            return null;
        });
        assertEquals(2, number(js(map, "geoMarkerCount()")));
        assertEquals(48.0, ((Number) js(map, "geoMarkers['a'].getLatLng().lat")).doubleValue(), 1e-9);
        assertEquals("undefined", js(map, "typeof geoMarkers['b']"));
    }

    @Test
    void titlesWithQuotesAreSafe() {
        final LeafletMapView map = FxTestSupport.readyMap();
        final String title = "O'Brien \"x\" \\ </script> Völs";
        FxTestSupport.onFx(() -> {
            map.showMarkers(List.of(new MapMarker("q", new LatLon(46, 11), title, MarkerColor.RED, false)));
            return null;
        });
        assertEquals(title, js(map, "geoMarkers['q'].options.title"));
    }

    @Test
    void callsBeforeReadyAreApplied() throws Exception {
        final LeafletMapView map = FxTestSupport.onFx(LeafletMapView::new);
        final CompletableFuture<Void> ready = FxTestSupport.onFx(() -> {
            new Scene(map, 800, 600);
            map.showMarkers(List.of(marker("early", 46, false)));
            map.showTrack("t", List.of(new TrackLine(List.of(new LatLon(46, 11), new LatLon(46.1, 11.1)), "#ff0000")));
            return map.displayMap(MapConfig.defaults());
        });
        ready.get(30, TimeUnit.SECONDS);
        assertEquals(1, number(js(map, "geoMarkerCount()")));
        assertEquals(1, number(js(map, "geoTrackCount()")));
    }

    @Test
    void tracksCanBeHiddenAndRemoved() {
        final LeafletMapView map = FxTestSupport.readyMap();
        FxTestSupport.onFx(() -> {
            map.showTrack("t", List.of(new TrackLine(List.of(new LatLon(46, 11), new LatLon(46.1, 11.1)), "#ff0000")));
            return null;
        });
        assertEquals(1, number(js(map, "geoVisibleTrackCount()")));
        FxTestSupport.onFx(() -> {
            map.setTrackVisible("t", false);
            return null;
        });
        assertEquals(0, number(js(map, "geoVisibleTrackCount()")));
        FxTestSupport.onFx(() -> {
            map.setTrackVisible("t", true);
            return null;
        });
        assertEquals(1, number(js(map, "geoVisibleTrackCount()")));
        FxTestSupport.onFx(() -> {
            map.removeTrack("t");
            return null;
        });
        assertEquals(0, number(js(map, "geoTrackCount()")));
    }

    @Test
    void fitBoundsWithoutPositionsKeepsTheView() {
        final LeafletMapView map = FxTestSupport.readyMap();
        final String view = "myMap.getCenter().lat + ',' + myMap.getCenter().lng + ',' + myMap.getZoom()";
        final Object before = js(map, view);
        FxTestSupport.onFx(() -> {
            map.fitBounds(List.of());
            return null;
        });
        assertEquals(before, js(map, view));
        FxTestSupport.onFx(() -> {
            map.fitBounds(List.of(new LatLon(46.5, 11.5)));
            return null;
        });
        assertEquals(46.5, ((Number) js(map, "myMap.getCenter().lat")).doubleValue(), 1e-6);
        assertTrue(number(js(map, "myMap.getZoom()")) >= 14);
    }

    @Test
    void manyMarkersLeaveNoGhosts() throws InterruptedException {
        final LeafletMapView map = FxTestSupport.readyMap();
        final List<MapMarker> markers = new ArrayList<>();
        for (int i = 0; i < 20000; i++) {
            markers.add(new MapMarker("m" + i, new LatLon(40 + (i % 1000) / 100.0, 10 + i / 2000.0), "m" + i, MarkerColor.BLUE, false));
        }
        // the last marker is the one still waiting longest if the cluster adds markers in chunks
        final List<MapMarker> lastSelected = new ArrayList<>(markers);
        lastSelected.set(19999, new MapMarker("m19999", markers.get(19999).position(), "m19999", MarkerColor.RED, true));
        // two separate updates - e.g. loading a big folder and selecting a file right away
        FxTestSupport.onFx(() -> {
            map.showMarkers(markers);
            return null;
        });
        FxTestSupport.onFx(() -> {
            map.showMarkers(lastSelected);
            return null;
        });
        // the cluster may still add markers later (chunked loading) - wait until nothing changes anymore
        int last = -1;
        for (int i = 0; i < 50; i++) {
            final int now = number(js(map, "geoClusteredCount()"));
            if (now == last) {
                break;
            }
            last = now;
            Thread.sleep(200);
        }
        assertEquals(19999, number(js(map, "geoClusteredCount()")));
        assertEquals(0, number(js(map, "geoCluster.getLayers().filter(function (m) { return m.geoId === 'm19999'; }).length")));
    }

    @Test
    void viewStaysInTheWorldWithTheMarkers() {
        final LeafletMapView map = FxTestSupport.readyMap();
        // zoomed far out the world is shown several times - the markers are only in the middle one;
        // e.g. zooming in again around the mouse ends up in a copy one turn further west
        js(map, "myMap.setView([35.5, -440.0], 5, {animate: false})");
        assertEquals(-80.0, ((Number) js(map, "myMap.getCenter().lng")).doubleValue(), 1e-6);
        assertEquals(35.5, ((Number) js(map, "myMap.getCenter().lat")).doubleValue(), 1e-6);
    }

    @Test
    void viewInsideTheWorldIsLeftAlone() {
        final LeafletMapView map = FxTestSupport.readyMap();
        // 11.55 wraps to 11.550000000000011 - that must not start a loop of setView / moveend
        final Object result = js(map, "try { myMap.setView([46.5, 11.55], 10, {animate: false}); 'ok'; } catch (e) { e.message; }");
        assertEquals("ok", result);
        assertEquals(11.55, ((Number) js(map, "myMap.getCenter().lng")).doubleValue(), 1e-9);
    }

    @Test
    void clusterOptionsComeFromTheConfig() {
        final LeafletMapView map = FxTestSupport.readyMap();
        assertEquals(40, number(js(map, "geoCluster.options.maxClusterRadius")));
        assertEquals(15, number(js(map, "geoCluster.options.disableClusteringAtZoom")));
    }

    @Test
    void trackWithSeveralColouredLines() {
        final LeafletMapView map = FxTestSupport.readyMap();
        FxTestSupport.onFx(() -> {
            map.showTrack("t", List.of(new TrackLine(List.of(new LatLon(46, 11), new LatLon(46.1, 11.1)), "#ff0000"),
                    new TrackLine(List.of(new LatLon(47, 12), new LatLon(47.1, 12.1)), "darkblue")));
            return null;
        });
        assertEquals(1, number(js(map, "geoTrackCount()")));
        assertEquals(2, number(js(map, "geoTracks['t'].getLayers().length")));
        assertEquals("darkblue", js(map, "geoTracks['t'].getLayers()[1].options.color"));
    }

    // a mouse event at x / y of the WebView (scene and WebView start at 0 / 0)
    private static MouseEvent mouse(javafx.event.EventType<MouseEvent> type, double x, double y, boolean ctrl, boolean shift) {
        return new MouseEvent(type, x, y, x, y, MouseButton.PRIMARY, 1, shift, ctrl, false, false,
                true, false, false, false, false, false, null);
    }

    private static List<String> dragArea(LeafletMapView map, double fromX, double fromY, double toX, double toY) {
        final List<String> events = new ArrayList<>();
        FxTestSupport.onFx(() -> {
            map.setMapListener(new MapListener() {
                @Override
                public void areaSelected(LatLon southWest, LatLon northEast, boolean shiftDown) {
                    events.add(southWest.latitude() < northEast.latitude() && southWest.longitude() < northEast.longitude()
                            ? "area " + shiftDown : "wrong corners");
                }
            });
            final WebView web = map.getWebView();
            web.fireEvent(mouse(MouseEvent.MOUSE_PRESSED, fromX, fromY, true, false));
            web.fireEvent(mouse(MouseEvent.MOUSE_DRAGGED, toX, toY, true, false));
            web.fireEvent(mouse(MouseEvent.MOUSE_RELEASED, toX, toY, true, false));
            return null;
        });
        return events;
    }

    @Test
    void ctrlDragSelectsAnArea() {
        final LeafletMapView map = FxTestSupport.readyMap();
        assertEquals(List.of("area false"), dragArea(map, 300, 200, 100, 400));
    }

    @Test
    void ctrlClickWithoutDragSelectsNoArea() {
        final LeafletMapView map = FxTestSupport.readyMap();
        assertEquals(List.of(), dragArea(map, 300, 200, 301, 201));
    }

    @Test
    void panToIsImmediate() {        final LeafletMapView map = FxTestSupport.readyMap();
        FxTestSupport.onFx(() -> {
            map.panTo(new LatLon(45.0, 12.0));
            return null;
        });
        assertEquals(45.0, ((Number) js(map, "myMap.getCenter().lat")).doubleValue(), 1e-6);
        assertEquals(12.0, ((Number) js(map, "myMap.getCenter().lng")).doubleValue(), 1e-6);
    }

    @Test
    void latLonAtRoundTrips() {
        final LeafletMapView map = FxTestSupport.readyMap();
        final LatLon position = FxTestSupport.onFx(() -> map.latLonAt(100, 80)).orElseThrow();
        final String point = (String) js(map,
                "getPointForLatLng(" + position.latitude() + ", " + position.longitude() + ").join(',')");
        final String[] xy = point.split(",");
        assertEquals(100.0, Double.parseDouble(xy[0]), 0.5);
        assertEquals(80.0, Double.parseDouble(xy[1]), 0.5);
    }

    @Test
    void secondDisplayMapStartsAgain() throws Exception {
        final LeafletMapView map = FxTestSupport.readyMap();
        FxTestSupport.onFx(() -> {
            map.showMarkers(List.of(marker("a", 46, false)));
            return null;
        });
        assertEquals(1, number(js(map, "geoMarkerCount()")));

        // e.g. GPXEditor after Preferences -> Import: a new page - calls until it is ready go to the new page
        final List<Boolean> readyAfterCall = new ArrayList<>();
        final CompletableFuture<Void> loaded = FxTestSupport.onFx(() -> {
            final CompletableFuture<Void> result = map.displayMap(MapConfig.defaults());
            readyAfterCall.add(map.isReady());
            map.showMarkers(List.of(marker("a", 46, false)));
            return result;
        });
        loaded.get(30, TimeUnit.SECONDS);
        assertEquals(List.of(false), readyAfterCall);
        assertEquals(1, number(js(map, "geoMarkerCount()")));
    }

    /**
     * Counts the console output of the page.
     */
    public static final class CountingCallback extends MapCallback {
        private final List<String> calls = new ArrayList<>();

        @Override
        public void log(String message) {
            calls.add("log " + message);
        }

        @Override
        public void warn(String message) {
            calls.add("warn " + message);
        }

        @Override
        public void error(String message) {
            calls.add("error " + message);
        }
    }

    @Test
    void consoleGoesToCallback() throws Exception {
        final CountingCallback callback = new CountingCallback();
        final LeafletMapView map = FxTestSupport.onFx(() -> new LeafletMapView(callback));
        FxTestSupport.onFx(() -> {
            new Scene(map, 800, 600);
            return map.displayMap(MapConfig.defaults());
        }).get(30, TimeUnit.SECONDS);
        js(map, "console.log('a'); console.warn('b'); console.error('c');");
        assertEquals(List.of("log a", "warn b", "error c"), callback.calls);
    }

    private static MapConfig config(List<MapLayer> overlays, ZoomControl zoomControl, Set<MapFeature> features) {
        return new MapConfig(List.of(MapLayer.OPENSTREETMAP, MapLayer.OPENTOPOMAP), overlays, new LatLon(47, 11), 10, 40, 15,
                zoomControl, features);
    }

    @Test
    void overlaysAndLayerControl() {
        final LeafletMapView map = FxTestSupport.readyMap(config(List.of(MapLayer.RAILWAY_LINES), ZoomControl.TOP_LEFT,
                EnumSet.noneOf(MapFeature.class)));
        assertEquals("Railways", js(map, "Object.keys(overlayMaps).join('|')"));
        assertEquals(2, number(js(map, "document.querySelectorAll('.leaflet-control-layers input[type=radio]').length")));
        assertEquals(1, number(js(map, "document.querySelectorAll('.leaflet-control-layers input[type=checkbox]').length")));
        assertEquals("object", js(map, "typeof controlLayer"));
        // the layer control numbers the layers itself (autoZIndex) - base layers below overlays, in their order
        assertTrue(number(js(map, "overlayMaps['Railways'].options.zIndex")) > number(js(map, "baseMaps['OpenTopoMap'].options.zIndex")));
        // the defaults have no overlays - but the variable exists for scripts that read it
        assertEquals("", js(FxTestSupport.readyMap(), "Object.keys(overlayMaps).join('|')"));
    }

    @Test
    void zoomControlTopRightOrNone() {
        final LeafletMapView right = FxTestSupport.readyMap(config(List.of(), ZoomControl.TOP_RIGHT, EnumSet.noneOf(MapFeature.class)));
        assertEquals(1, number(js(right, "document.querySelectorAll('.leaflet-top.leaflet-right .leaflet-control-zoom').length")));
        assertEquals(0, number(js(right, "document.querySelectorAll('.leaflet-top.leaflet-left .leaflet-control-zoom').length")));
        // below the layer control in the same corner - as in GPXEditor
        assertEquals(Boolean.TRUE, js(right, "(function() { var c = Array.from(document.querySelector('.leaflet-top.leaflet-right').children);"
                + " return c.indexOf(document.querySelector('.leaflet-control-layers')) < c.indexOf(document.querySelector('.leaflet-control-zoom')); })()"));
        final LeafletMapView none = FxTestSupport.readyMap(config(List.of(), ZoomControl.NONE, EnumSet.noneOf(MapFeature.class)));
        assertEquals(0, number(js(none, "document.querySelectorAll('.leaflet-control-zoom').length")));
        assertEquals(1, number(js(FxTestSupport.readyMap(), "document.querySelectorAll('.leaflet-top.leaflet-left .leaflet-control-zoom').length")));
    }

    @Test
    void coordinatesOnlyWithFeature() {
        final LeafletMapView without = FxTestSupport.readyMap(config(List.of(), ZoomControl.TOP_LEFT, EnumSet.noneOf(MapFeature.class)));
        assertEquals("undefined", js(without, "typeof geoCoordinatesText"));
        assertEquals(0, number(js(without, "document.querySelectorAll('.geo-coordinates').length")));
        final LeafletMapView with = FxTestSupport.readyMap(config(List.of(), ZoomControl.TOP_LEFT, EnumSet.of(MapFeature.COORDINATES)));
        assertEquals("function", js(with, "typeof geoCoordinatesText"));
        js(with, "myMap.fire('mousemove', {latlng: L.latLng(47.123456, 11.654321)}); myMap.setView([46.5, 10.5], 12, {animate: false});");
        assertEquals("Mouse: 47.12346 | 11.65432\nCenter: 46.50000 | 10.50000", js(with, "geoCoordinatesText()"));
    }

    @Test
    void coordinatesFirstInTopLeft() {
        final LeafletMapView map = FxTestSupport.readyMap(config(List.of(), ZoomControl.TOP_LEFT, EnumSet.of(MapFeature.COORDINATES)));
        // e.g. a control of the application added later in the same corner
        js(map, "L.control.scale({position: 'topleft'}).addTo(myMap);");
        assertEquals(Boolean.TRUE, js(map, "document.querySelector('.leaflet-top.leaflet-left').children[0].classList.contains('geo-coordinates')"));
        assertEquals(3, number(js(map, "document.querySelector('.leaflet-top.leaflet-left').children.length")));
    }

    @Test
    void markerEventsReachTheListener() {
        final LeafletMapView map = FxTestSupport.readyMap();
        final List<String> events = new ArrayList<>();
        FxTestSupport.onFx(() -> {
            map.setMapListener(new MapListener() {
                @Override
                public void markerClicked(String id, boolean shiftDown) {
                    events.add("click " + id + " " + shiftDown);
                }

                @Override
                public void markerMoved(String id, LatLon position) {
                    events.add("moved " + id + " " + position.latitude() + " " + position.longitude());
                }
            });
            map.showMarkers(List.of(marker("s", 46, true)));
            return null;
        });
        js(map, "geoMarkers['s'].fire('click')");
        js(map, "geoMarkers['s'].setLatLng([47, 12]); geoMarkers['s'].fire('dragend')");
        assertEquals(List.of("click s false", "moved s 47.0 12.0"), events);
    }

    // 1x1 transparent PNG
    private static final String PNG = "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg==";
    private static final PngIcon ICON = new PngIcon("iconTest", PNG, 24, 24, 12, 13);

    private static void show(LeafletMapView map, MapMarker... markers) {
        FxTestSupport.onFx(() -> {
            map.showMarkers(List.of(markers));
            return null;
        });
    }

    private static MapMarker fixed(String id, MapIcon icon, MarkerOptions options) {
        return new MapMarker(id, new LatLon(46.5, 11.5), id, icon, options);
    }

    // counts the icons sent to the page from now on
    private static void countIconsSent(LeafletMapView map) {
        js(map, "var geoAddIconCalls = 0; var geoAddIconOriginal = geoAddIcon;"
                + " geoAddIcon = function() { geoAddIconCalls++; return geoAddIconOriginal.apply(this, arguments); };");
    }

    @Test
    void unclusteredMarkerIsOnMap() {
        final LeafletMapView map = FxTestSupport.readyMap();
        show(map, fixed("a", MarkerColor.GREEN, MarkerOptions.FIXED));
        assertEquals(Boolean.TRUE, js(map, "myMap.hasLayer(geoMarker('a'))"));
        assertEquals(0, number(js(map, "geoClusteredCount()")));
        assertEquals(Boolean.FALSE, js(map, "geoMarker('a').options.draggable"));
    }

    @Test
    void pngIconSentOncePerPage() throws Exception {
        final LeafletMapView map = FxTestSupport.readyMap();
        countIconsSent(map);
        show(map, fixed("a", ICON, MarkerOptions.FIXED), fixed("b", ICON, MarkerOptions.FIXED));
        show(map, fixed("a", ICON, MarkerOptions.FIXED.withZIndexOffset(5)), fixed("c", ICON, MarkerOptions.FIXED));
        FxTestSupport.onFx(() -> {
            map.registerIcon(ICON);
            return null;
        });
        assertEquals(1, number(js(map, "geoAddIconCalls")));
        assertEquals("24,24", js(map, "geoIcon('iconTest').options.iconSize.join(',')"));
        assertEquals("12,13", js(map, "geoIcon('iconTest').options.iconAnchor.join(',')"));
        assertTrue(((String) js(map, "geoMarker('a')._icon.src")).startsWith("data:image/png;base64,"));

        // a new page needs the icon again
        FxTestSupport.onFx(() -> map.displayMap(MapConfig.defaults())).get(30, TimeUnit.SECONDS);
        countIconsSent(map);
        show(map, fixed("a", ICON, MarkerOptions.FIXED));
        assertEquals(1, number(js(map, "geoAddIconCalls")));
        assertEquals(Boolean.TRUE, js(map, "myMap.hasLayer(geoMarker('a'))"));
    }

    @Test
    void colorIconIsKnownByName() {
        final LeafletMapView map = FxTestSupport.readyMap();
        assertEquals(Boolean.TRUE, js(map, "geoIcon('greenIcon') === greenIcon"));
    }

    @Test
    void circleIconIsCircleMarker() {
        final LeafletMapView map = FxTestSupport.readyMap();
        show(map, fixed("c", new CircleIcon(4, "red", "yellow", 1, 1.0), MarkerOptions.FIXED));
        assertEquals(Boolean.TRUE, js(map, "geoMarker('c') instanceof L.CircleMarker"));
        assertEquals("4|red|yellow|1|1", js(map, "var o = geoMarker('c').options; [o.radius, o.color, o.fillColor, o.weight, o.fillOpacity].join('|')"));
        assertEquals(Boolean.TRUE, js(map, "myMap.hasLayer(geoMarker('c'))"));
    }

    @Test
    void labelIsPermanentTooltip() {
        final LeafletMapView map = FxTestSupport.readyMap();
        show(map, fixed("a", MarkerColor.BLUE, MarkerOptions.FIXED.withLabel("W1")));
        assertEquals(Boolean.TRUE, js(map, "geoMarker('a').getTooltip().options.permanent"));
        assertEquals("geo-label", js(map, "geoMarker('a').getTooltip().options.className"));
        assertEquals("W1", js(map, "geoMarker('a').getTooltip().getElement().textContent"));
        // its style comes from GeoMap.css
        assertEquals("14px", js(map, "getComputedStyle(document.querySelector('.geo-label')).fontSize"));
    }

    @Test
    void highlightedHasRedBackground() {
        final LeafletMapView map = FxTestSupport.readyMap();
        show(map, fixed("a", ICON, MarkerOptions.FIXED.withHighlighted(true)));
        assertEquals("red", js(map, "geoMarker('a')._icon.style.backgroundColor"));
        show(map, fixed("a", ICON, MarkerOptions.FIXED));
        assertTrue(!"red".equals(js(map, "geoMarker('a')._icon.style.backgroundColor")));
    }

    // listener that writes what it gets
    private static List<String> listen(LeafletMapView map) {
        final List<String> events = new ArrayList<>();
        FxTestSupport.onFx(() -> {
            map.setMapListener(new MapListener() {
                @Override
                public void markerClicked(String id, boolean shiftDown) {
                    events.add("click " + id);
                }

                @Override
                public void markerMoved(String id, LatLon position) {
                    events.add("moved " + id + " " + position.latitude() + " " + position.longitude());
                }

                @Override
                public void markerHovered(String id, LatLon position, boolean entered) {
                    events.add("hover " + id + " " + position.latitude() + " " + position.longitude() + " " + entered);
                }
            });
            return null;
        });
        return events;
    }

    @Test
    void notClickableReportsNothing() {
        final LeafletMapView map = FxTestSupport.readyMap();
        final List<String> events = listen(map);
        show(map, fixed("a", MarkerColor.BLUE, MarkerOptions.FIXED), fixed("b", MarkerColor.BLUE, MarkerOptions.FIXED.withClickable(true)));
        js(map, "geoMarker('a').fire('click'); geoMarker('b').fire('click');");
        assertEquals(List.of("click b"), events);
    }

    @Test
    void hoverIsReported() {
        final LeafletMapView map = FxTestSupport.readyMap();
        final List<String> events = listen(map);
        show(map, fixed("a", MarkerColor.BLUE, MarkerOptions.FIXED), fixed("c", new CircleIcon(4, "red", "yellow", 1, 1.0), MarkerOptions.FIXED));
        js(map, "geoMarker('a').fire('mouseover'); geoMarker('a').fire('mouseout'); geoMarker('c').fire('mouseover');");
        assertEquals(List.of("hover a 46.5 11.5 true", "hover a 46.5 11.5 false", "hover c 46.5 11.5 true"), events);
    }

    private static void showTrack(LeafletMapView map, String id, TrackLine... lines) {
        FxTestSupport.onFx(() -> {
            map.showTrack(id, List.of(lines));
            return null;
        });
    }

    private static List<LatLon> points(double... coordinates) {
        final List<LatLon> result = new ArrayList<>();
        for (int i = 0; i < coordinates.length; i += 2) {
            result.add(new LatLon(coordinates[i], coordinates[i + 1]));
        }
        return result;
    }

    @Test
    void trackLineStyleAndTooltip() {
        final LeafletMapView map = FxTestSupport.readyMap();
        showTrack(map, "t", new TrackLine(points(46, 11, 46.1, 11.1), "red", 5, 0.5, "square", "Tour 'A'"));
        assertEquals("red|5|0.5|square", js(map, "var o = geoTrackLines('t')[0].options; [o.color, o.weight, o.opacity, o.lineCap].join('|')"));
        assertEquals("Tour 'A'", js(map, "var l = geoTrackLines('t')[0]; l.openTooltip(); l.getTooltip().getElement().textContent"));
        assertEquals(Boolean.TRUE, js(map, "geoTrackLines('t')[0].getTooltip().options.sticky"));
        // GeoTagger's lines: defaults and no tooltip
        showTrack(map, "g", new TrackLine(points(46, 11, 46.1, 11.1), "#ff0000"));
        assertEquals("#ff0000|3|0.8|round|true", js(map, "var o = geoTrackLines('g')[0].options; [o.color, o.weight, o.opacity, o.lineCap, geoTrackLines('g')[0].getTooltip() === undefined || geoTrackLines('g')[0].getTooltip() === null].join('|')"));
    }

    @Test
    void setTrackStyleChangesAllLines() {
        final LeafletMapView map = FxTestSupport.readyMap();
        showTrack(map, "t", new TrackLine(points(46, 11, 46.1, 11.1), "red"), new TrackLine(points(47, 12, 47.1, 12.1), "blue"));
        FxTestSupport.onFx(() -> {
            map.setTrackStyle("t", "green", 7, 0.3, "butt");
            return null;
        });
        for (int i = 0; i < 2; i++) {
            assertEquals("green|7|0.3|butt|true", js(map, "var l = geoTrackLines('t')[" + i + "]; var o = l.options;"
                    + " [o.color, o.weight, o.opacity, o.lineCap, myMap.hasLayer(l)].join('|')"));
        }
    }

    @Test
    void selectedCircleStaysOnTopAfterStyleChange() {
        // review plan 3b, minor 4: the line is drawn anew for the style - a selected circle must stay above it
        final LeafletMapView map = FxTestSupport.readyMap();
        showTrack(map, "t", new TrackLine(points(46, 11, 46.1, 11.1), "red"));
        show(map, fixed("c", new CircleIcon(4, "red", "yellow", 1, 1.0), MarkerOptions.FIXED));
        FxTestSupport.onFx(() -> {
            map.setTrackStyle("t", "green", 7, 0.3, "butt");
            return null;
        });
        assertEquals(Boolean.TRUE, js(map, "var p = geoMarker('c')._path; p.parentNode.lastChild === p"));
    }

    @Test
    void trackLinesAccessor() {
        final LeafletMapView map = FxTestSupport.readyMap();
        showTrack(map, "t", new TrackLine(points(46, 11, 46.1, 11.1), "red"), new TrackLine(points(47, 12, 47.1, 12.1), "blue"));
        assertEquals(2, number(js(map, "geoTrackLines('t').length")));
        assertEquals(0, number(js(map, "geoTrackLines('unknown').length")));
    }

    @Test
    void registeredLineIsRemovedWithTrack() {
        final LeafletMapView map = FxTestSupport.readyMap();
        js(map, "var drawn = L.polyline([[46, 11], [46.1, 11.1]]).addTo(myMap); geoRegisterTrack('r', drawn);");
        assertEquals(Boolean.TRUE, js(map, "geoTrackLines('r')[0] === drawn"));
        FxTestSupport.onFx(() -> {
            map.removeTrack("r");
            return null;
        });
        assertEquals(Boolean.FALSE, js(map, "myMap.hasLayer(drawn)"));
        assertEquals(0, number(js(map, "geoTrackLines('r').length")));
    }

    @Test
    void draggedMarkerMovesItsLinePoint() {
        final LeafletMapView map = FxTestSupport.readyMap();
        final List<String> events = listen(map);
        showTrack(map, "t", new TrackLine(points(46, 11, 46.1, 11.1, 46.2, 11.2, 46.3, 11.3), "red"));
        show(map, new MapMarker("m", new LatLon(46.2, 11.2), "m", MarkerColor.BLUE,
                MarkerOptions.FIXED.withDraggable(true).withLinePoint(new LinePoint("t", 0, 2))));
        js(map, "geoMarker('m').fire('dragstart'); geoMarker('m').setLatLng([46.25, 11.15]); geoMarker('m').fire('drag');");
        assertEquals("46.25,11.15", js(map, "var p = geoTrackLines('t')[0].getLatLngs()[2]; p.lat + ',' + p.lng"));
        assertEquals("46.1,11.1|46.3,11.3", js(map, "var l = geoTrackLines('t')[0].getLatLngs(); l[1].lat + ',' + l[1].lng + '|' + l[3].lat + ',' + l[3].lng"));
        js(map, "geoMarker('m').fire('dragend');");
        assertEquals(List.of("moved m 46.25 11.15"), events);
    }

    @Test
    void draggedCircleMovesItsLinePoint() {
        final LeafletMapView map = FxTestSupport.readyMap();
        final List<String> events = listen(map);
        // 8 digits as GPS devices write them - the point is found by its index
        showTrack(map, "t", new TrackLine(points(46.00123456, 11.00123456, 46.10123456, 11.10123456, 46.20123456, 11.20123456), "red"));
        show(map, new MapMarker("c", new LatLon(46.20123456, 11.20123456), "", new CircleIcon(4, "red", "yellow", 1, 1.0),
                MarkerOptions.FIXED.withDraggable(true).withLinePoint(new LinePoint("t", 0, 2))));
        js(map, "geoMarker('c').fire('mousedown'); myMap.fire('mousemove', {latlng: L.latLng(46.3, 11.3)});");
        assertEquals(Boolean.FALSE, js(map, "myMap.dragging.enabled()"));
        assertEquals("46.3,11.3", js(map, "var p = geoTrackLines('t')[0].getLatLngs()[2]; p.lat + ',' + p.lng"));
        js(map, "geoMarker('c').fire('mouseup');");
        assertEquals(Boolean.TRUE, js(map, "myMap.dragging.enabled()"));
        assertEquals(List.of("moved c 46.3 11.3"), events);
        // the map no longer moves the circle
        js(map, "myMap.fire('mousemove', {latlng: L.latLng(45, 10)});");
        assertEquals("46.3,11.3", js(map, "var p = geoMarker('c').getLatLng(); p.lat + ',' + p.lng"));
    }

    @Test
    void circleWithoutDraggingStaysPut() {
        final LeafletMapView map = FxTestSupport.readyMap();
        final List<String> events = listen(map);
        show(map, fixed("c", new CircleIcon(4, "red", "yellow", 1, 1.0), MarkerOptions.FIXED));
        js(map, "geoMarker('c').fire('mousedown'); myMap.fire('mousemove', {latlng: L.latLng(46.3, 11.3)}); geoMarker('c').fire('mouseup');");
        assertEquals("46.5,11.5", js(map, "var p = geoMarker('c').getLatLng(); p.lat + ',' + p.lng"));
        assertEquals(List.of(), events);
    }

    @Test
    void circleClickedWithoutMovingReportsNothing() {
        final LeafletMapView map = FxTestSupport.readyMap();
        final List<String> events = listen(map);
        show(map, fixed("c", new CircleIcon(4, "red", "yellow", 1, 1.0), MarkerOptions.FIXED.withDraggable(true)));
        js(map, "geoMarker('c').fire('mousedown'); geoMarker('c').fire('mouseup');");
        assertEquals(Boolean.TRUE, js(map, "myMap.dragging.enabled()"));
        assertEquals(List.of(), events);
    }

    @Test
    void trackShownAgainIsUpdatedInPlace() {
        final LeafletMapView map = FxTestSupport.readyMap();
        showTrack(map, "t", new TrackLine(points(46, 11, 46.1, 11.1), "red", 5, 0.5, "square", "old"));
        js(map, "var before = geoTrackLines('t')[0];");
        showTrack(map, "t", new TrackLine(points(46, 11, 46.2, 11.2), "blue", 3, 0.8, "round", "new"));
        // same line: it keeps its place in the drawing order, e.g. below the markers drawn after it
        assertEquals(Boolean.TRUE, js(map, "geoTrackLines('t')[0] === before && myMap.hasLayer(before)"));
        assertEquals("46.2,11.2|blue|3|0.8|round", js(map, "var l = geoTrackLines('t')[0]; var p = l.getLatLngs()[1]; var o = l.options;"
                + " [p.lat + ',' + p.lng, o.color, o.weight, o.opacity, o.lineCap].join('|')"));
        assertEquals("new", js(map, "var l = geoTrackLines('t')[0]; l.openTooltip(); l.getTooltip().getElement().textContent"));
        // another number of lines: drawn anew
        showTrack(map, "t", new TrackLine(points(46, 11, 46.1, 11.1), "red"), new TrackLine(points(47, 12, 47.1, 12.1), "red"));
        assertEquals(2, number(js(map, "geoTrackLines('t').length")));
        assertEquals(Boolean.FALSE, js(map, "myMap.hasLayer(before)"));
    }

    @Test
    void textsAreEscaped() {
        final LeafletMapView map = FxTestSupport.readyMap();
        // shown as text, not as HTML
        final String text = "O'Brien \"x\" \\ </script>\n<b>Völs</b> &amp; <img src=x onerror=\"jscallback.log('injected')\">";
        show(map, new MapMarker("q", new LatLon(46, 11), text, ICON, MarkerOptions.FIXED.withLabel(text)));
        showTrack(map, "t", new TrackLine(points(46, 11, 46.1, 11.1), "red", 5, 0.5, "square", text));
        assertEquals(text, js(map, "geoMarker('q').options.title"));
        assertEquals(text, js(map, "geoMarker('q').getTooltip().getElement().textContent"));
        assertEquals(0, number(js(map, "geoMarker('q').getTooltip().getElement().getElementsByTagName('img').length")));
        assertEquals(text, js(map, "var l = geoTrackLines('t')[0]; l.openTooltip(); l.getTooltip().getElement().textContent"));
        assertEquals(0, number(js(map, "geoTrackLines('t')[0].getTooltip().getElement().getElementsByTagName('img').length")));
    }
}