// GeoHelper: markers by id (clustered unless selected), tracks by id, pixel <-> lat/lng
var geoMarkers = {};
// geoClusterOptions is set by LeafletMapView from MapConfig - always with chunkedLoading: false: markers still
// waiting for their chunk can't be removed (removeLayer ignores them) and would be added later anyway - ghosts
var geoCluster = L.markerClusterGroup(geoClusterOptions);
var geoSelected = L.layerGroup();
var geoTracks = {};
myMap.addLayer(geoCluster);
myMap.addLayer(geoSelected);

// zoomed far out the world repeats - markers and tracks exist only in the middle copy: keep the view there
// (worldCopyJump does this while dragging only, not e.g. for zooming around the mouse)
function geoKeepInWorld() {
    var center = myMap.getCenter();
    // only outside the world: wrapLatLng changes e.g. 11.55 to 11.550000000000011, comparing its result would loop
    if (center.lng < -180 || center.lng > 180) {
        myMap.setView(myMap.wrapLatLng(center), myMap.getZoom(), { animate: false });
    }
}
myMap.on('moveend', geoKeepInWorld);

// ctrl + drag draws a selection rectangle (in Java) - the map must neither move nor box-zoom meanwhile
// same as GPXEditor MapHelper.js
function geoDisableCtrlDrag(e) {
    if (e.originalEvent.ctrlKey) {
        myMap.dragging.disable();
        myMap.boxZoom.disable();
    }
}
function geoEnableCtrlDrag(e) {
    if (e.originalEvent.ctrlKey) {
        myMap.dragging.enable();
        myMap.boxZoom.enable();
    }
}
myMap.on('mousedown', geoDisableCtrlDrag);
myMap.on('mouseup', geoEnableCtrlDrag);

function geoRemoveMarker(id) {
    var marker = geoMarkers[id];
    if (marker) {
        geoCluster.removeLayer(marker);
        geoSelected.removeLayer(marker);
        delete geoMarkers[id];
    }
}

// own PNG icons by name (LeafletMapView.registerIcon) - the colours of leaflet-color-markers are global variables
var geoIcons = {};
function geoAddIcon(name, url, width, height, anchorX, anchorY) {
    geoIcons[name] = L.icon({ iconUrl: url, iconSize: [width, height], iconAnchor: [anchorX, anchorY], popupAnchor: [0, 0] });
}
// for own scripts as well, e.g. GPXEditor's search results
function geoIcon(name) {
    return geoIcons.hasOwnProperty(name) ? geoIcons[name] : window[name];
}
function geoMarker(id) {
    return geoMarkers[id];
}

// a text of a label or tooltip shown as text, not as HTML (e.g. "<Nord>" in a name) - newlines as line breaks
function geoTextNode(text) {
    var span = document.createElement('span');
    span.textContent = text;
    span.style.whiteSpace = 'pre-line';
    return span;
}

function geoCreateMarker(data) {
    var marker;
    if (data.icon.kind === 'circle') {
        // drawn by the renderer of the map, e.g. a canvas (GPXEditor)
        marker = L.circleMarker([data.lat, data.lng], { radius: data.icon.radius, color: data.icon.color,
            fillColor: data.icon.fillColor, weight: data.icon.weight, fillOpacity: data.icon.fillOpacity,
            renderer: myMap.options.renderer });
    } else {
        marker = L.marker([data.lat, data.lng], { title: data.title, icon: geoIcon(data.icon.name),
            draggable: data.draggable, zIndexOffset: data.zIndexOffset });
        if (data.highlighted) {
            // the icon is created each time the marker is added to the map
            marker.on('add', function () {
                this._icon.style.backgroundColor = 'red';
            });
        }
    }
    marker.geoId = data.id;
    marker.geoLine = data.line;
    if (data.label !== null) {
        marker.bindTooltip(geoTextNode(data.label), { permanent: true, direction: 'right', className: 'geo-label' });
    }
    if (data.clickable) {
        marker.on('click', function (e) {
            jscallback.markerClicked(this.geoId, e.originalEvent ? e.originalEvent.shiftKey : false);
        });
    }
    marker.on('mouseover', function () {
        var position = this.getLatLng();
        jscallback.markerHovered(this.geoId, position.lat, position.lng, true);
    });
    marker.on('mouseout', function () {
        var position = this.getLatLng();
        jscallback.markerHovered(this.geoId, position.lat, position.lng, false);
    });
    if (data.icon.kind === 'circle') {
        if (data.draggable) {
            geoMakeCircleDraggable(marker);
        }
    } else {
        // the point of the line follows while dragging
        marker.on('drag', function () {
            geoMoveLinePoint(this.geoLine, this.getLatLng());
        });
        marker.on('dragend', function () {
            var position = this.getLatLng();
            jscallback.markerMoved(this.geoId, position.lat, position.lng);
        });
    }
    return marker;
}

// line: {track, index, point} of a marker or null - the point is found by its index, not by its position (the
// positions of line and marker may differ in the last digits)
function geoMoveLinePoint(line, latlng) {
    if (line === null || typeof line === 'undefined') {
        return;
    }
    var lines = geoTrackLines(line.track);
    if (line.index >= lines.length) {
        return;
    }
    var latlngs = lines[line.index].getLatLngs();
    if (line.point < latlngs.length) {
        latlngs.splice(line.point, 1, L.latLng(latlng.lat, latlng.lng));
        lines[line.index].setLatLngs(latlngs);
    }
}

// a circle marker can't be dragged by Leaflet: mouse down on it, the map follows the mouse, mouse up ends it (same
// as GPXEditor's former makeDraggable)
function geoMakeCircleDraggable(marker) {
    // a click without moving the mouse reports nothing
    var moved = false;
    var follow = function (e) {
        moved = true;
        marker.setLatLng(e.latlng);
        geoMoveLinePoint(marker.geoLine, e.latlng);
    };
    var dragging = false;
    var end = function () {
        if (!dragging) {
            return;
        }
        dragging = false;
        myMap.dragging.enable();
        myMap.off('mousemove', follow);
        myMap.off('mouseup', end);
        if (moved) {
            var position = marker.getLatLng();
            jscallback.markerMoved(marker.geoId, position.lat, position.lng);
        }
    };
    marker.on('mousedown', function () {
        dragging = true;
        moved = false;
        myMap.dragging.disable();
        myMap.on('mousemove', follow);
        // the mouse may be released beside the circle
        myMap.on('mouseup', end);
    });
    marker.on('mouseup', end);
}

// list: [{id, lat, lng, title, icon: {kind, ...}, clustered, draggable, clickable, zIndexOffset, label, highlighted, line}]
// - replaces markers with the same id
function geoUpdateMarkers(list) {
    var clustered = [];
    for (var i = 0; i < list.length; i++) {
        var data = list[i];
        geoRemoveMarker(data.id);
        var marker = geoCreateMarker(data);
        geoMarkers[data.id] = marker;
        if (data.clustered) {
            clustered.push(marker);
        } else {
            geoSelected.addLayer(marker);
        }
    }
    geoCluster.addLayers(clustered);
}

function geoRemoveMarkers(ids) {
    for (var i = 0; i < ids.length; i++) {
        geoRemoveMarker(ids[i]);
    }
}

function geoMarkerCount() { return Object.keys(geoMarkers).length; }
function geoClusteredCount() { return geoCluster.getLayers().length; }

function geoRemoveTrack(id) {
    if (geoTracks[id]) {
        myMap.removeLayer(geoTracks[id]);
        delete geoTracks[id];
    }
}

// lines: [{coords: [[lat, lng], ...], color, weight, opacity, lineCap, tooltip}] - shown, hidden and removed together
function geoShowTrack(id, lines) {
    var existing = geoTrackLines(id);
    if (existing.length > 0 && existing.length === lines.length) {
        // same number of lines: changed in place - they keep their place in the drawing order, e.g. below the
        // selected circles on a canvas, which otherwise can't be grabbed anymore
        for (var j = 0; j < lines.length; j++) {
            existing[j].setLatLngs(lines[j].coords);
            existing[j].setStyle({ color: lines[j].color, weight: lines[j].weight, opacity: lines[j].opacity,
                lineCap: lines[j].lineCap });
            geoBindLineTooltip(existing[j], lines[j].tooltip);
        }
        return;
    }
    geoRemoveTrack(id);
    var polylines = [];
    for (var i = 0; i < lines.length; i++) {
        var polyline = L.polyline(lines[i].coords, { color: lines[i].color, weight: lines[i].weight,
            opacity: lines[i].opacity, lineCap: lines[i].lineCap });
        geoBindLineTooltip(polyline, lines[i].tooltip);
        polylines.push(polyline);
    }
    geoTracks[id] = L.featureGroup(polylines).addTo(myMap);
}

// tooltip: text or null
function geoBindLineTooltip(polyline, tooltip) {
    polyline.unbindTooltip();
    if (tooltip !== null) {
        polyline.bindTooltip(geoTextNode(tooltip), { sticky: true });
    }
}

// style: {color, weight, opacity, lineCap} for all lines of the track
function geoSetTrackStyle(id, style) {
    var lines = geoTrackLines(id);
    for (var i = 0; i < lines.length; i++) {
        lines[i].setStyle(style);
        // the canvas of GPXEditor doesn't always repaint after setStyle - same as its former updateMarkerStyle
        if (myMap.hasLayer(lines[i])) {
            lines[i].remove();
            lines[i].addTo(myMap);
        }
    }
    // the line is drawn last now - selected circles go on top again, otherwise they can't be grabbed at their center
    geoSelected.eachLayer(function (layer) {
        if (layer instanceof L.Path) {
            layer.bringToFront();
        }
    });
}

// the lines of a track, e.g. for own scripts that edit them - empty for an unknown track
function geoTrackLines(id) {
    return geoTracks[id] ? geoTracks[id].getLayers() : [];
}

// a line that exists already (e.g. drawn by the user) becomes the track with this id - removed with removeTrack
function geoRegisterTrack(id, layer) {
    geoRemoveTrack(id);
    geoTracks[id] = L.featureGroup([layer]).addTo(myMap);
}

function geoSetTrackVisible(id, visible) {
    var track = geoTracks[id];
    if (!track) {
        return;
    }
    if (visible && !myMap.hasLayer(track)) {
        track.addTo(myMap);
    } else if (!visible) {
        myMap.removeLayer(track);
    }
}

function geoTrackCount() { return Object.keys(geoTracks).length; }
function geoVisibleTrackCount() {
    var count = 0;
    for (var id in geoTracks) {
        if (myMap.hasLayer(geoTracks[id])) {
            count++;
        }
    }
    return count;
}

function geoFitBounds(coords) {
    if (coords.length === 0) {
        return;
    }
    // no animation: the map jumps, and its state is final right away
    if (coords.length === 1) {
        myMap.setView(coords[0], Math.max(myMap.getZoom(), 14), { animate: false });
    } else {
        myMap.fitBounds(coords, { padding: [20, 20], maxZoom: 16, animate: false });
    }
}

// popup at a marker - opened at its position, so that it works for a clustered marker as well (plan 9); its links
// are reported to Java with the marker id
var geoPopup = null;
function geoShowPopup(id, html) {
    var marker = geoMarkers[id];
    if (!marker) {
        return;
    }
    var content = document.createElement('div');
    content.innerHTML = html;
    var links = content.querySelectorAll('a[data-link]');
    for (var i = 0; i < links.length; i++) {
        links[i].addEventListener('click', function (e) {
            e.preventDefault();
            jscallback.popupLinkClicked(id, this.getAttribute('data-link'));
        });
    }
    // closeOnClick false: Leaflet would close it on any click, also on a marker or a cluster the user opens to get to
    // a file - GeoTagger moves the popup to the file the click selects (manual check of GeoTagger plan 10)
    geoPopup = L.popup({ maxWidth: 400, closeOnClick: false }).setLatLng(marker.getLatLng()).setContent(content).openOn(myMap);
}
// a click on the map itself still closes it - clicks on markers don't reach the map (bubblingMouseEvents false)
myMap.on('click', function () {
    if (geoPopup !== null) {
        myMap.closePopup(geoPopup);
    }
});
function geoPopupOpen() {
    return geoPopup !== null && myMap.hasLayer(geoPopup);
}

// a position without a file, e.g. the selected track point (GeoTagger plan 12) - a circle, not draggable
var geoPosition = null;
function geoShowPosition(lat, lng) {
    geoHidePosition();
    geoPosition = L.circleMarker([lat, lng], { radius: 7, color: '#d000d0', weight: 2, fillColor: '#d000d0',
        fillOpacity: 0.4, interactive: false }).addTo(myMap);
}
function geoHidePosition() {
    if (geoPosition !== null) {
        myMap.removeLayer(geoPosition);
        geoPosition = null;
    }
}
// for tests: "lat,lng" or null
function geoPositionShown() {
    if (geoPosition === null) {
        return null;
    }
    var position = geoPosition.getLatLng();
    return position.lat + ',' + position.lng;
}

// the id of the file marker whose icon is at this point of the map container - null for a cluster or the map
// itself (GeoTagger plan 12)
function geoMarkerIdAt(x, y) {
    var element = document.elementFromPoint(x, y);
    var icon = element ? element.closest('.leaflet-marker-icon') : null;
    if (!icon) {
        return null;
    }
    for (var id in geoMarkers) {
        if (geoMarkers[id]._icon === icon) {
            return id;
        }
    }
    return null;
}
// for tests: the middle of a marker's icon in the map container, null if it isn't shown on its own
function geoMarkerIconCenter(id) {
    var marker = geoMarkers[id];
    if (!marker || !marker._icon) {
        return null;
    }
    var bounds = marker._icon.getBoundingClientRect();
    return [bounds.left + bounds.width / 2, bounds.top + bounds.height / 2];
}

// x / y relative to the map container - same as GPXEditor MapHelper.js
function getLatLngForPoint(x, y) {
    var latlng = myMap.containerPointToLatLng(L.point(x, y));
    return [latlng.lat, latlng.lng];
}

function getPointForLatLng(lat, lng) {
    var point = myMap.latLngToContainerPoint(L.latLng(lat, lng));
    return [point.x, point.y];
}