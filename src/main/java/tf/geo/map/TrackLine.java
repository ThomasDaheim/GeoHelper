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
import tf.geo.LatLon;

/**
 * One line of a track, e.g. a segment of a GPX track.
 *
 * @param points points of the line
 * @param color CSS colour, e.g. "#e6194b" or "darkblue"
 * @param weight width in pixels
 * @param opacity opacity, 0 .. 1
 * @param lineCap end of the line: "round", "butt" or "square"
 * @param tooltip text shown while the mouse is over the line - null for none
 */
public record TrackLine(List<LatLon> points, String color, double weight, double opacity, String lineCap, String tooltip) {
    /**
     * A line 3 pixels wide, opacity 0.8, round ends, no tooltip - as GeoTagger shows its tracks.
     *
     * @param points points of the line
     * @param color CSS colour, e.g. "#e6194b" or "darkblue"
     */
    public TrackLine(List<LatLon> points, String color) {
        this(points, color, 3, 0.8, "round", null);
    }
}