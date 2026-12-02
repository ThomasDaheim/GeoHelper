// GeoHelper MapFeature.COORDINATES: coordinates of the mouse and of the center - like GPXEditor's MousePosition and
// MapCenter (plan 9) in one box, first in the top left corner (plan 3a, K6)
var GeoCoordinates = L.Control.extend({
    options: { position: 'topleft' },
    onAdd: function () {
        var div = L.DomUtil.create('div', 'geo-coordinates');
        div.style.cssText = 'background: rgba(255, 255, 255, 0.8); padding: 2px 6px; font: 12px sans-serif; color: #333;';
        L.DomEvent.disableClickPropagation(div);
        this.mouse = L.DomUtil.create('div', '', div);
        this.center = L.DomUtil.create('div', '', div);
        this.mouse.textContent = 'Mouse: –';
        return div;
    }
});
var geoCoordinates = new GeoCoordinates().addTo(myMap);
// above all other controls of the corner, also the ones added before (e.g. the zoom buttons) - controls added later
// to a top corner are appended below
(function () {
    var box = geoCoordinates.getContainer();
    box.parentNode.insertBefore(box, box.parentNode.firstChild);
})();

function geoFormatLatLng(latlng) {
    var wrapped = myMap.wrapLatLng(latlng);
    return wrapped.lat.toFixed(5) + ' | ' + wrapped.lng.toFixed(5);
}
function geoUpdateCenter() {
    geoCoordinates.center.textContent = 'Center: ' + geoFormatLatLng(myMap.getCenter());
}
myMap.on('mousemove', function (e) {
    geoCoordinates.mouse.textContent = 'Mouse: ' + geoFormatLatLng(e.latlng);
});
myMap.on('move', geoUpdateCenter);
geoUpdateCenter();

// both lines, for tests
function geoCoordinatesText() {
    return geoCoordinates.mouse.textContent + '\n' + geoCoordinates.center.textContent;
}
