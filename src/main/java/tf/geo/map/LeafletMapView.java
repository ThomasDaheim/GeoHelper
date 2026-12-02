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

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import javafx.beans.value.ChangeListener;
import javafx.concurrent.Worker;
import javafx.geometry.Point2D;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.web.WebEngine;
import javafx.scene.web.WebView;
import netscape.javascript.JSException;
import netscape.javascript.JSObject;
import tf.geo.LatLon;

/**
 * Leaflet map in a WebView - copied from GPXEditor's LeafletMapView (a backport of Stefan Saring's sportstracker
 * leafletmap) and decoupled: no preferences, no TrackMap.
 * Markers are kept by id: showMarkers() gets all wanted markers and sends only the changes to the page.
 * Calls before the map is ready are kept and executed once it is.
 * <p>
 * Extending the map (e.g. GPXEditor's TrackMap): a subclass loads its own scripts and styles in {@link #onMapCreated()}
 * with {@link #runScript(Class, String)} and {@link #addStyle(Class, String)}, runs JavaScript with
 * {@link #execScript(String)} or {@link #whenReady(String)} and passes its own {@link MapCallback} subclass to
 * {@link #LeafletMapView(MapCallback)} for its own callback methods.
 */
public class LeafletMapView extends StackPane {
    private static final Logger LOGGER = Logger.getLogger(LeafletMapView.class.getName());
    private static final String RESOURCES = "/tf/geo/map/leaflet/";
    // 1.9.4 leads to flickering tiles with JavaFX >= 20 - see GPXEditor
    private static final String LEAFLET = "leaflet/leaflet.1.8.0.min";

    private final WebView webView = new WebView();
    private final WebEngine engine = webView.getEngine();
    // field: the WebView only keeps a weak reference to the bridge object
    private final MapCallback callback;
    private final Map<String, MapMarker> shownMarkers = new LinkedHashMap<>();
    // PNG icons sent to the page (or waiting for it) by name - a new page needs them again
    private final Map<String, PngIcon> sentIcons = new HashMap<>();
    private final List<Runnable> pending = new ArrayList<>();
    private boolean ready = false;
    // smaller rectangles count as a click
    private static final double MIN_AREA = 3;
    private final Rectangle selectRect = new Rectangle();
    // where the ctrl + drag started - null while no area is drawn
    private Point2D selectStart;

    /**
     * Creates the map view - it shows no map until {@link #displayMap(MapConfig)}.
     */
    public LeafletMapView() {
        this(new MapCallback());
    }

    /**
     * Creates the map view with an own bridge object, e.g. with further callback methods for own scripts.
     *
     * @param callback "jscallback" and "console" of the page - a public class with public methods
     */
    protected LeafletMapView(MapCallback callback) {
        this.callback = Objects.requireNonNull(callback);
        getChildren().add(webView);
        // the application shows its own context menu
        webView.setContextMenuEnabled(false);
        initAreaSelection();
    }

    // ctrl + drag draws a rectangle and reports the area - same as GPXEditor TrackMap.handleMouseCntrl*;
    // GeoMap.js stops the map from moving meanwhile
    private void initAreaSelection() {
        selectRect.getStyleClass().add("selectRect");
        selectRect.setFill(Color.rgb(30, 144, 255, 0.15));
        selectRect.setStroke(Color.DODGERBLUE);
        selectRect.getStrokeDashArray().setAll(4.0, 4.0);
        selectRect.setManaged(false);
        selectRect.setMouseTransparent(true);
        selectRect.setVisible(false);
        getChildren().add(selectRect);

        webView.addEventFilter(MouseEvent.MOUSE_PRESSED, event -> {
            if (event.isControlDown() && event.getButton() == MouseButton.PRIMARY) {
                selectStart = new Point2D(event.getX(), event.getY());
                resizeSelection(event);
                selectRect.setVisible(true);
                event.consume();
            }
        });
        webView.addEventFilter(MouseEvent.MOUSE_DRAGGED, event -> {
            if (selectStart != null) {
                resizeSelection(event);
                event.consume();
            }
        });
        webView.addEventFilter(MouseEvent.MOUSE_RELEASED, event -> {
            if (selectStart != null) {
                resizeSelection(event);
                selectRect.setVisible(false);
                selectStart = null;
                event.consume();
                // a click with ctrl is not an area
                if (selectRect.getWidth() >= MIN_AREA && selectRect.getHeight() >= MIN_AREA) {
                    reportArea(event.isShiftDown());
                }
            }
        });
    }

    private void resizeSelection(MouseEvent event) {
        selectRect.setX(Math.min(selectStart.getX(), event.getX()));
        selectRect.setY(Math.min(selectStart.getY(), event.getY()));
        selectRect.setWidth(Math.abs(event.getX() - selectStart.getX()));
        selectRect.setHeight(Math.abs(event.getY() - selectStart.getY()));
    }

    private void reportArea(boolean shiftDown) {
        final Optional<LatLon> upperLeft = latLonAt(selectRect.getX(), selectRect.getY());
        final Optional<LatLon> lowerRight = latLonAt(selectRect.getX() + selectRect.getWidth(), selectRect.getY() + selectRect.getHeight());
        if (upperLeft.isEmpty() || lowerRight.isEmpty()) {
            return;
        }
        final LatLon southWest = new LatLon(Math.min(upperLeft.get().latitude(), lowerRight.get().latitude()),
                Math.min(upperLeft.get().longitude(), lowerRight.get().longitude()));
        final LatLon northEast = new LatLon(Math.max(upperLeft.get().latitude(), lowerRight.get().latitude()),
                Math.max(upperLeft.get().longitude(), lowerRight.get().longitude()));
        callback.listener().areaSelected(southWest, northEast, shiftDown);
    }

    /**
     * Loads the map page and creates the map. Called again it loads a new page: calls until it is ready go to the new
     * page, markers shown on the old page are shown again by the next showMarkers().
     *
     * @param config layers and initial view
     * @return completed once the map is ready - exceptionally with IllegalStateException if the page can't be loaded
     */
    public CompletableFuture<Void> displayMap(MapConfig config) {
        Objects.requireNonNull(config);
        if (ready) {
            // a new page (plan 3a, K9) - nothing of the old one is on it; calls still waiting for the first page
            // (not ready yet) stay and go to the new one
            ready = false;
            shownMarkers.clear();
            sentIcons.clear();
        }
        final CompletableFuture<Void> result = new CompletableFuture<>();
        engine.setJavaScriptEnabled(true);
        final ChangeListener<Worker.State> loaded = new ChangeListener<>() {
            @Override
            public void changed(javafx.beans.value.ObservableValue<? extends Worker.State> observable,
                    Worker.State oldState, Worker.State state) {
                if (state == Worker.State.SUCCEEDED) {
                    observable.removeListener(this);
                    setUpMap(config);
                    result.complete(null);
                } else if (state == Worker.State.FAILED || state == Worker.State.CANCELLED) {
                    observable.removeListener(this);
                    result.completeExceptionally(new IllegalStateException("Map page can't be loaded"));
                }
            }
        };
        engine.getLoadWorker().stateProperty().addListener(loaded);
        engine.load(Objects.requireNonNull(LeafletMapView.class.getResource(RESOURCES + "leafletmap.html")).toExternalForm());
        return result;
    }

    // same order as GPXEditor: callback, styles, scripts, layers, map, controls - then our own script, then the hook
    private void setUpMap(MapConfig config) {
        final JSObject window = (JSObject) engine.executeScript("window");
        window.setMember("jscallback", callback);
        // console.log / warn / error of all scripts - e.g. GPXEditor's scripts use them
        window.setMember("console", callback);

        addOwnStyle(LEAFLET + ".css");
        addOwnStyle("markercluster/MarkerCluster.min.css");
        addOwnStyle("markercluster/MarkerCluster.Default.min.css");
        addOwnStyle("GeoMap.css");
        runOwnScript(LEAFLET + ".js");
        runOwnScript("leaflet-color-markers/leaflet-color-markers.min.js");
        runOwnScript("markercluster/leaflet.markercluster-src.min.js");
        runOwnScript("QuadKeyTileLayer.min.js");

        final List<MapLayer> layers = config.baseLayers();
        execScript("var baseMaps = {" + layers.stream()
                .map(layer -> Js.string(layer.name()) + ": " + layer.jsCode())
                .collect(Collectors.joining(",\n")) + "};");
        final StringBuilder map = new StringBuilder("var myMap = L.map('map', {center: [")
                .append(Js.number(config.initialCenter().latitude())).append(", ")
                .append(Js.number(config.initialCenter().longitude())).append("], zoom: ").append(config.initialZoom())
                // dragging beyond -180 / 180 jumps back to the world with the markers - see also GeoMap.js
                .append(", worldCopyJump: true");
        if (!layers.isEmpty()) {
            map.append(", layers: [baseMaps[").append(Js.string(layers.get(0).name())).append("]]");
        }

        // always defined - scripts of the applications read it (e.g. GPXEditor's LayerControl.js)
        execScript("var overlayMaps = {" + config.overlays().stream()
                .map(layer -> Js.string(layer.name()) + ": " + layer.jsCode())
                .collect(Collectors.joining(",\n")) + "};");
        // own zoom control below - its position comes from the config
        map.append(", zoomControl: false});\nmyMap.attributionControl.setPrefix('Leaflet');");
        execScript(map.toString());
        if (layers.size() + config.overlays().size() > 1) {
            execScript("var controlLayer = L.control.layers(baseMaps, overlayMaps).addTo(myMap);");
        }
        execScript("L.control.scale({imperial: false}).addTo(myMap);");
        // after the layer control: in the same corner the zoom buttons are below it - as in GPXEditor (plan 3a)
        if (config.zoomControl() != ZoomControl.NONE) {
            execScript("L.control.zoom({position: " + Js.string(config.zoomControl().position()) + "}).addTo(myMap);");
        }
        // read by GeoMap.js - no chunkedLoading, see there
        execScript("var geoClusterOptions = {maxClusterRadius: " + config.clusterRadius()
                + ", disableClusteringAtZoom: " + config.noClusteringFromZoom()
                + ", spiderfyOnMaxZoom: true, chunkedLoading: false};");
        runOwnScript("GeoMap.js");
        for (MapFeature feature : config.features()) {
            feature.styles().forEach(this::addOwnStyle);
            feature.scripts().forEach(this::runOwnScript);
        }

        onMapCreated();

        ready = true;
        final List<Runnable> calls = new ArrayList<>(pending);
        pending.clear();
        calls.forEach(Runnable::run);
    }

    /**
     * Hook for subclasses: called once per page after the map, its layers, controls and scripts exist - before
     * {@link #isReady()} is true and the calls waiting for the map are executed. E.g. to load own scripts and styles.
     */
    protected void onMapCreated() {
        // nothing to add here
    }

    /**
     * @return the bridge object of the page - for subclasses with their own MapCallback
     */
    protected MapCallback callback() {
        return callback;
    }

    /**
     * @return true once the map is shown and accepts markers and tracks directly
     */
    public boolean isReady() {
        return ready;
    }

    /**
     * Shows exactly these markers - only the differences to the markers shown so far are sent to the page.
     *
     * @param markers all markers that shall be on the map
     * @throws IllegalArgumentException if two markers have the same id
     */
    public void showMarkers(Collection<MapMarker> markers) {
        final MarkerDiff diff = MarkerDiff.between(shownMarkers, markers);
        if (diff.isEmpty()) {
            return;
        }
        diff.removed().forEach(shownMarkers::remove);
        diff.changed().forEach(marker -> shownMarkers.put(marker.id(), marker));

        final StringBuilder script = new StringBuilder();
        // icons first - the markers use them
        diff.changed().forEach(marker -> {
            if (marker.icon() instanceof PngIcon icon) {
                script.append(iconScript(icon));
            }
        });
        if (!diff.removed().isEmpty()) {
            script.append("geoRemoveMarkers([")
                    .append(diff.removed().stream().map(Js::string).collect(Collectors.joining(",")))
                    .append("]);\n");
        }
        if (!diff.changed().isEmpty()) {
            script.append("geoUpdateMarkers([")
                    .append(diff.changed().stream().map(LeafletMapView::markerJson).collect(Collectors.joining(",\n")))
                    .append("]);");
        }
        whenReady(script.toString());
    }

    /**
     * Makes a PNG known to the page as icon - also for own scripts, which get it with geoIcon(name). Sent once per page;
     * markers with a PngIcon register it themselves.
     *
     * @param icon the icon
     */
    public void registerIcon(PngIcon icon) {
        final String script = iconScript(icon);
        if (!script.isEmpty()) {
            whenReady(script);
        }
    }

    // script that sends the icon to the page - empty if it was sent already
    private String iconScript(PngIcon icon) {
        if (icon.equals(sentIcons.get(icon.name()))) {
            return "";
        }
        sentIcons.put(icon.name(), icon);
        return "geoAddIcon(" + Js.string(icon.name()) + ", " + Js.string("data:image/png;base64," + icon.base64()) + ", "
                + icon.width() + ", " + icon.height() + ", " + icon.anchorX() + ", " + icon.anchorY() + ");\n";
    }

    private static String markerJson(MapMarker marker) {
        final MarkerOptions options = marker.options();
        final LinePoint line = options.linePoint();
        return "{\"id\":" + Js.string(marker.id())
                + ",\"lat\":" + Js.number(marker.position().latitude())
                + ",\"lng\":" + Js.number(marker.position().longitude())
                + ",\"title\":" + Js.string(Objects.requireNonNullElse(marker.title(), ""))
                + ",\"icon\":" + iconJson(marker.icon())
                + ",\"clustered\":" + options.clustered()
                + ",\"draggable\":" + options.draggable()
                + ",\"clickable\":" + options.clickable()
                + ",\"zIndexOffset\":" + options.zIndexOffset()
                + ",\"label\":" + (options.label() != null ? Js.string(options.label()) : "null")
                + ",\"highlighted\":" + options.highlighted()
                + ",\"line\":" + (line != null
                        ? "{\"track\":" + Js.string(line.trackId()) + ",\"index\":" + line.line() + ",\"point\":" + line.point() + "}"
                        : "null")
                + "}";
    }

    private static String iconJson(MapIcon icon) {
        return switch (icon) {
            case MarkerColor color -> "{\"kind\":\"color\",\"name\":" + Js.string(color.jsIcon()) + "}";
            case PngIcon png -> "{\"kind\":\"png\",\"name\":" + Js.string(png.name()) + "}";
            case CircleIcon circle -> "{\"kind\":\"circle\",\"radius\":" + circle.radius()
                    + ",\"color\":" + Js.string(circle.color()) + ",\"fillColor\":" + Js.string(circle.fillColor())
                    + ",\"weight\":" + circle.weight() + ",\"fillOpacity\":" + Js.number(circle.fillOpacity()) + "}";
        };
    }

    /**
     * Shows a track as lines - replaces a track with the same id. All lines are shown, hidden and removed together.
     *
     * @param id id of the track, e.g. the path of the GPX file
     * @param lines its lines, e.g. the segments, each in its own colour
     */
    public void showTrack(String id, List<TrackLine> lines) {
        whenReady("geoShowTrack(" + Js.string(id) + ", " + lines.stream()
                .map(line -> "{\"coords\":" + coordinates(line.points()) + "," + styleJson(line.color(), line.weight(), line.opacity(), line.lineCap())
                        + ",\"tooltip\":" + (line.tooltip() != null ? Js.string(line.tooltip()) : "null") + "}")
                .collect(Collectors.joining(",", "[", "]")) + ");");
    }

    private static String styleJson(String color, double weight, double opacity, String lineCap) {
        return "\"color\":" + Js.string(color) + ",\"weight\":" + Js.number(weight) + ",\"opacity\":" + Js.number(opacity)
                + ",\"lineCap\":" + Js.string(lineCap);
    }

    /**
     * Changes the style of all lines of a shown track.
     *
     * @param id id of a track shown with showTrack()
     * @param color CSS colour
     * @param weight width in pixels
     * @param opacity opacity, 0 .. 1
     * @param lineCap end of the line: "round", "butt" or "square"
     */
    public void setTrackStyle(String id, String color, double weight, double opacity, String lineCap) {
        whenReady("geoSetTrackStyle(" + Js.string(id) + ", {" + styleJson(color, weight, opacity, lineCap) + "});");
    }

    /**
     * @param id id of a track shown with showTrack()
     * @param visible false hides the track, true shows it again
     */
    public void setTrackVisible(String id, boolean visible) {
        whenReady("geoSetTrackVisible(" + Js.string(id) + ", " + visible + ");");
    }

    /**
     * @param id id of a track shown with showTrack()
     */
    public void removeTrack(String id) {
        whenReady("geoRemoveTrack(" + Js.string(id) + ");");
    }

    /**
     * Shows all positions - nothing happens for none, one position is centered with zoom 14 or more.
     *
     * @param positions positions to show
     */
    public void fitBounds(Collection<LatLon> positions) {
        if (positions.isEmpty()) {
            return;
        }
        whenReady("geoFitBounds(" + coordinates(positions) + ");");
    }

    /**
     * Opens a popup at a marker - also if the marker is in a cluster right now. Only one popup is open at a time.
     *
     * @param markerId id of a shown marker - nothing happens for an unknown one
     * @param popup what the popup shows; a click on one of its links is reported with MapListener.popupLinkClicked
     */
    public void showPopup(String markerId, MapPopup popup) {
        whenReady("geoShowPopup(" + Js.string(markerId) + ", " + Js.string(popup.html()) + ");");
    }

    /**
     * Closes the open popup, if any.
     */
    public void closePopup() {
        whenReady("myMap.closePopup();");
    }

    /**
     * Marks a position without a file, e.g. a selected track point - a circle; replaces the one shown before.
     *
     * @param position where to show it
     */
    public void showPosition(LatLon position) {
        whenReady("geoShowPosition(" + Js.number(position.latitude()) + ", " + Js.number(position.longitude()) + ");");
    }

    /**
     * Removes the circle of showPosition(), if any.
     */
    public void hidePosition() {
        whenReady("geoHidePosition();");
    }

    /**
     * @param x x relative to the WebView, e.g. MouseEvent.getX()
     * @param y y relative to the WebView
     * @return the id of the marker whose icon is there - empty for a cluster, the map itself or while the map isn't
     * ready
     */
    public Optional<String> markerIdAt(double x, double y) {
        if (!ready) {
            return Optional.empty();
        }
        return execScript("geoMarkerIdAt(" + Js.number(x) + ", " + Js.number(y) + ");") instanceof String id
                ? Optional.of(id) : Optional.empty();
    }

    /**
     * @return true while a popup opened with showPopup() is open - the user may have closed it meanwhile
     */
    public boolean isPopupOpen() {
        return ready && Boolean.TRUE.equals(execScript("geoPopupOpen();"));
    }

    /**
     * @param position new center of the map - the zoom stays
     */
    public void panTo(LatLon position) {
        // no animation: the map jumps, and its state is final right away
        whenReady("myMap.panTo([" + Js.number(position.latitude()) + ", " + Js.number(position.longitude())
                + "], {animate: false});");
    }

    /**
     * @param x x relative to the WebView, e.g. MouseEvent.getX()
     * @param y y relative to the WebView
     * @return the position at this point - empty while the map isn't ready
     */
    public Optional<LatLon> latLonAt(double x, double y) {
        if (!ready) {
            return Optional.empty();
        }
        final Object result = execScript("getLatLngForPoint(" + Js.number(x) + ", " + Js.number(y) + ");");
        if (!(result instanceof JSObject latLng)) {
            return Optional.empty();
        }
        return Optional.of(normalized(((Number) latLng.getSlot(0)).doubleValue(), ((Number) latLng.getSlot(1)).doubleValue()));
    }

    // Leaflet repeats the world horizontally - longitudes outside -180 .. 180 are mapped back, latitudes clamped
    static LatLon normalized(double latitude, double longitude) {
        // only outside: the modulo arithmetic changes e.g. 11.15 to 11.149999999999977 (plan 3b)
        final double wrapped = longitude >= -180 && longitude <= 180 ? longitude : ((longitude + 180) % 360 + 360) % 360 - 180;
        return new LatLon(Math.max(-90, Math.min(90, latitude)), wrapped);
    }

    /**
     * @param listener gets clicks and drags of the markers
     */
    public void setMapListener(MapListener listener) {
        callback.setListener(listener);
    }

    /**
     * @return the WebView showing the map - e.g. for drag & drop and mouse handlers
     */
    public WebView getWebView() {
        return webView;
    }

    /**
     * Unloads the page - called when the application ends or the map isn't needed anymore.
     */
    public void dispose() {
        ready = false;
        pending.clear();
        shownMarkers.clear();
        sentIcons.clear();
        engine.load("about:blank");
    }

    private static String coordinates(Collection<LatLon> positions) {
        return positions.stream()
                .map(position -> "[" + Js.number(position.latitude()) + "," + Js.number(position.longitude()) + "]")
                .collect(Collectors.joining(",", "[", "]"));
    }

    /**
     * Runs the script once the map is ready - right away if it is, otherwise after the page is set up.
     *
     * @param script JavaScript for the map page
     */
    protected void whenReady(String script) {
        if (ready) {
            execScript(script);
        } else {
            pending.add(() -> execScript(script));
        }
    }

    /**
     * Adds a style sheet from the resources to the page, e.g. in {@link #onMapCreated()}.
     *
     * @param anchor class whose module / class loader has the resource - e.g. the subclass
     * @param resource absolute resource path, e.g. "/leaflet/MyStyle.css"
     * @throws IllegalStateException if the resource doesn't exist
     */
    protected void addStyle(Class<?> anchor, String resource) {
        execScript("var geoStyle = document.createElement('style'); geoStyle.textContent = "
                + Js.string(resourceText(anchor, resource)) + "; document.head.appendChild(geoStyle);");
    }

    /**
     * Runs a script from the resources in the page, e.g. in {@link #onMapCreated()}.
     *
     * @param anchor class whose module / class loader has the resource - e.g. the subclass
     * @param resource absolute resource path, e.g. "/leaflet/MyScript.js"
     * @throws IllegalStateException if the resource doesn't exist
     */
    protected void runScript(Class<?> anchor, String resource) {
        execScript(resourceText(anchor, resource));
    }

    private void addOwnStyle(String resource) {
        addStyle(LeafletMapView.class, RESOURCES + resource);
    }

    private void runOwnScript(String resource) {
        runScript(LeafletMapView.class, RESOURCES + resource);
    }

    private static String resourceText(Class<?> anchor, String resource) {
        try (InputStream in = anchor.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalStateException("Missing map resource " + resource);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    /**
     * Runs a script in the page right away - failures are logged.
     *
     * @param script JavaScript for the map page
     * @return the result of the script, null if it failed
     */
    protected Object execScript(String script) {
        try {
            return engine.executeScript(script);
        } catch (JSException ex) {
            LOGGER.log(Level.SEVERE, "Script failed: " + script.substring(0, Math.min(200, script.length())), ex);
            return null;
        }
    }
}