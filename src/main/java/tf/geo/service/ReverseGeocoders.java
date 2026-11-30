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

import java.util.Objects;

/**
 * Builds the reverse geocoder of a {@link PlaceService} from the values the user entered.
 */
public final class ReverseGeocoders {
    private ReverseGeocoders() {
    }

    /**
     * @param service the service
     * @param geoNamesUser GeoNames user name - used for GeoNames
     * @param mapboxToken Mapbox access token - used for Mapbox
     * @param language language of the names, e.g. "de" - empty or null for the default of the service
     * @return the service with these values, talking HTTP via {@link JdkHttpTransport}
     * @throws GeoServiceException of kind CONFIGURATION if the user name or token of the service is missing
     */
    public static ReverseGeocoder create(PlaceService service, String geoNamesUser, String mapboxToken, String language)
            throws GeoServiceException {
        return create(service, geoNamesUser, mapboxToken, language, new JdkHttpTransport());
    }

    /**
     * @param service the service
     * @param geoNamesUser GeoNames user name - used for GeoNames
     * @param mapboxToken Mapbox access token - used for Mapbox
     * @param language language of the names, e.g. "de" - empty or null for the default of the service
     * @param transport HTTP access
     * @return the service with these values
     * @throws GeoServiceException of kind CONFIGURATION if the user name or token of the service is missing
     */
    public static ReverseGeocoder create(PlaceService service, String geoNamesUser, String mapboxToken, String language,
            HttpTransport transport) throws GeoServiceException {
        Objects.requireNonNull(service, "service");
        final String trimmedLanguage = language == null ? "" : language.trim();
        return switch (service) {
            case MAPBOX -> new MapboxReverseGeocoder(credential(mapboxToken,
                    "Please enter your Mapbox access token in the preferences"), trimmedLanguage, transport);
            case GEONAMES -> new GeoNamesReverseGeocoder(credential(geoNamesUser,
                    "Please enter your GeoNames user name in the preferences"), trimmedLanguage, transport);
        };
    }

    private static String credential(String text, String missing) throws GeoServiceException {
        final String value = text == null ? "" : text.trim();
        if (value.isEmpty()) {
            throw new GeoServiceException(GeoServiceException.Kind.CONFIGURATION, missing);
        }
        return value;
    }
}
