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

import tf.geo.LatLon;

/**
 * What the user does on the map - called on the JavaFX thread.
 */
public interface MapListener {
    /**
     * @param id id of the clicked marker
     * @param shiftDown true if shift was pressed - e.g. to add to the selection
     */
    default void markerClicked(String id, boolean shiftDown) {
    }

    /**
     * @param id id of the marker the user dragged
     * @param position where it was dropped
     */
    default void markerMoved(String id, LatLon position) {
    }

    /**
     * The mouse entered or left a marker - e.g. for a context menu that depends on the marker under the mouse.
     *
     * @param id id of the marker
     * @param position where the marker is
     * @param entered true when the mouse entered it, false when it left
     */
    default void markerHovered(String id, LatLon position, boolean entered) {
    }

    /**
     * The user drew a rectangle with ctrl + drag - same as GPXEditor's selection of waypoints.
     *
     * @param southWest lower left corner
     * @param northEast upper right corner
     * @param shiftDown true if shift was pressed as well - e.g. to add to the selection
     */
    default void areaSelected(LatLon southWest, LatLon northEast, boolean shiftDown) {
    }

    /**
     * A link in a popup was clicked - see LeafletMapView.showPopup.
     *
     * @param markerId id of the marker the popup belongs to
     * @param linkId id of the link, see MapPopup.Link
     */
    default void popupLinkClicked(String markerId, String linkId) {
    }
}