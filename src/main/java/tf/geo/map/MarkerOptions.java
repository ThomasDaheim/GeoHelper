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

/**
 * How a marker behaves on the map.
 *
 * @param clustered true: in the cluster with the other clustered markers; false: always shown on its own
 * @param draggable true: the user can drag it, reported with MapListener.markerMoved
 * @param clickable true: clicks are reported with MapListener.markerClicked
 * @param zIndexOffset higher numbers are on top
 * @param label permanent text beside the marker, e.g. the name of a waypoint - null for none
 * @param highlighted true: the icon gets a red background, e.g. for a selected waypoint
 * @param linePoint point of a track that follows the marker while it is dragged - null for none
 */
public record MarkerOptions(boolean clustered, boolean draggable, boolean clickable, int zIndexOffset, String label,
        boolean highlighted, LinePoint linePoint) {
    /**
     * Not clustered, not draggable, not clickable, no label, not highlighted, on no line.
     */
    public static final MarkerOptions FIXED = new MarkerOptions(false, false, false, 0, null, false, null);

    /**
     * @param value see {@link #clustered()}
     * @return these options with the new value
     */
    public MarkerOptions withClustered(boolean value) {
        return new MarkerOptions(value, draggable, clickable, zIndexOffset, label, highlighted, linePoint);
    }

    /**
     * @param value see {@link #draggable()}
     * @return these options with the new value
     */
    public MarkerOptions withDraggable(boolean value) {
        return new MarkerOptions(clustered, value, clickable, zIndexOffset, label, highlighted, linePoint);
    }

    /**
     * @param value see {@link #clickable()}
     * @return these options with the new value
     */
    public MarkerOptions withClickable(boolean value) {
        return new MarkerOptions(clustered, draggable, value, zIndexOffset, label, highlighted, linePoint);
    }

    /**
     * @param value see {@link #zIndexOffset()}
     * @return these options with the new value
     */
    public MarkerOptions withZIndexOffset(int value) {
        return new MarkerOptions(clustered, draggable, clickable, value, label, highlighted, linePoint);
    }

    /**
     * @param value see {@link #label()}
     * @return these options with the new value
     */
    public MarkerOptions withLabel(String value) {
        return new MarkerOptions(clustered, draggable, clickable, zIndexOffset, value, highlighted, linePoint);
    }

    /**
     * @param value see {@link #highlighted()}
     * @return these options with the new value
     */
    public MarkerOptions withHighlighted(boolean value) {
        return new MarkerOptions(clustered, draggable, clickable, zIndexOffset, label, value, linePoint);
    }

    /**
     * @param value see {@link #linePoint()}
     * @return these options with the new value
     */
    public MarkerOptions withLinePoint(LinePoint value) {
        return new MarkerOptions(clustered, draggable, clickable, zIndexOffset, label, highlighted, value);
    }
}