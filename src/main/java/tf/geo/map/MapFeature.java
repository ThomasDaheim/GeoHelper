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

/**
 * Parts of the map an application switches on in its MapConfig - self-contained extensions both applications may use
 * (plan 3a, K6). Further ones (e.g. ruler, graticule) can follow as more values.
 */
public enum MapFeature {
    /**
     * Coordinates of the mouse and of the center of the map - one box first in the top left corner.
     */
    COORDINATES(List.of("GeoCoordinates.js"), List.of());

    private final List<String> scripts;
    private final List<String> styles;

    MapFeature(List<String> scripts, List<String> styles) {
        this.scripts = scripts;
        this.styles = styles;
    }

    /**
     * @return scripts of the feature, relative to the leaflet resources of GeoHelper - run in this order
     */
    public List<String> scripts() {
        return scripts;
    }

    /**
     * @return style sheets of the feature, relative to the leaflet resources of GeoHelper - added before the scripts
     */
    public List<String> styles() {
        return styles;
    }
}
