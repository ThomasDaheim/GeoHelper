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
package tf.geo.service;

import java.util.List;
import java.util.OptionalDouble;
import tf.geo.LatLon;

/**
 * Elevation of positions in meters - from local SRTM tiles or a web service.
 */
public interface ElevationProvider {
    /**
     * @param positions positions to look up
     * @return elevation per position, in the same order - empty where the provider has no value
     * @throws GeoServiceException if a request to a service failed - its kind tells whether a retry makes sense
     */
    List<OptionalDouble> elevations(List<LatLon> positions) throws GeoServiceException;

    /**
     * @return name for messages, e.g. "SRTM"
     */
    String name();

    /**
     * Stands in for a source that isn't set up (no SRTM folder, no API key) - tells the user only when it is asked.
     *
     * @param name name of the missing source, e.g. "openrouteservice"
     * @param message what the user has to do, e.g. "Please enter your openrouteservice API key in the preferences"
     * @return a provider that fails each lookup with a {@link GeoServiceException.Kind#CONFIGURATION} exception
     */
    static ElevationProvider unavailable(String name, String message) {
        return new ElevationProvider() {
            @Override
            public List<OptionalDouble> elevations(List<LatLon> positions) throws GeoServiceException {
                throw new GeoServiceException(GeoServiceException.Kind.CONFIGURATION, message);
            }

            @Override
            public String name() {
                return name;
            }
        };
    }
}
