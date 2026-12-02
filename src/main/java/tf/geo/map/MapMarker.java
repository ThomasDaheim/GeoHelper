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

import java.util.Objects;
import tf.geo.LatLon;

/**
 * One marker on the map.
 *
 * @param id unique id - used for updates and in the callbacks
 * @param position where the marker is
 * @param title tooltip of the marker
 * @param icon what is shown: a colour, an own PNG or a circle
 * @param options how it behaves: clustering, dragging, clicking, ...
 */
public record MapMarker(String id, LatLon position, String title, MapIcon icon, MarkerOptions options) {
    /**
     * @param id unique id - used for updates and in the callbacks
     * @param position where the marker is
     * @param title tooltip of the marker
     * @param icon what is shown: a colour, an own PNG or a circle
     * @param options how it behaves: clustering, dragging, clicking, ...
     * @throws NullPointerException if id, position, icon or options is null
     */
    public MapMarker {
        Objects.requireNonNull(id);
        Objects.requireNonNull(position);
        Objects.requireNonNull(icon);
        Objects.requireNonNull(options);
    }

    /**
     * A coloured marker as GeoTagger uses it: clustered unless selected; a selected one can be dragged and is on top.
     * All can be clicked.
     *
     * @param id unique id - used for updates and in the callbacks
     * @param position where the marker is
     * @param title tooltip of the marker
     * @param color colour of the icon
     * @param selected selected markers are not clustered, can be dragged and are on top
     */
    public MapMarker(String id, LatLon position, String title, MarkerColor color, boolean selected) {
        this(id, position, title, color, new MarkerOptions(!selected, selected, true, selected ? 1000 : 0, null, false, null));
    }

    /**
     * @return the colour of the icon - null for a PNG or a circle
     */
    public MarkerColor color() {
        return icon instanceof MarkerColor color ? color : null;
    }

    /**
     * GeoTagger's "selected" of the short constructor: on the map itself, not in a cluster, and draggable.
     *
     * @return true for a marker that isn't clustered and can be dragged
     */
    public boolean selected() {
        return !options.clustered() && options.draggable();
    }
}