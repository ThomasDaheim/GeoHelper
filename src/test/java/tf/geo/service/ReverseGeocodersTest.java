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

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

// cases moved from GeoTagger's PlaceServiceFactoryTest (plan 2b)
class ReverseGeocodersTest {
    private static final HttpTransport UNUSED = FakeTransport.failing();

    @Test
    void mapboxNeedsToken() {
        final GeoServiceException ex = assertThrows(GeoServiceException.class,
                () -> ReverseGeocoders.create(PlaceService.MAPBOX, "demo", " ", "de", UNUSED));
        assertEquals(GeoServiceException.Kind.CONFIGURATION, ex.kind());
        assertEquals("Please enter your Mapbox access token in the preferences", ex.getMessage());
        assertEquals(GeoServiceException.Kind.CONFIGURATION, assertThrows(GeoServiceException.class,
                () -> ReverseGeocoders.create(PlaceService.MAPBOX, "demo", null, "de")).kind());
    }

    @Test
    void geoNamesNeedsUser() {
        final GeoServiceException ex = assertThrows(GeoServiceException.class,
                () -> ReverseGeocoders.create(PlaceService.GEONAMES, " ", "tok", "de", UNUSED));
        assertEquals(GeoServiceException.Kind.CONFIGURATION, ex.kind());
        assertEquals("Please enter your GeoNames user name in the preferences", ex.getMessage());
    }

    @Test
    void createsChosenService() throws GeoServiceException {
        assertEquals("Mapbox", ReverseGeocoders.create(PlaceService.MAPBOX, "", "tok", "en").name());
        assertEquals("GeoNames", ReverseGeocoders.create(PlaceService.GEONAMES, "demo", "", null).name());
        assertEquals("Mapbox", ReverseGeocoders.create(PlaceService.MAPBOX, null, " tok ", " de ", UNUSED).name());
    }

    @Test
    void toStringIsLabel() {
        assertEquals("GeoNames", PlaceService.GEONAMES.toString());
        assertEquals("Mapbox", PlaceService.MAPBOX.toString());
        assertEquals("Mapbox", PlaceService.MAPBOX.label());
    }
}
