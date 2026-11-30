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
 * A place together with the parts that are too precise to tell places apart - address, postcode and district.
 * Kept beside {@link Place} so that two positions in the same district of a city still give equal places.
 *
 * @param place the place itself
 * @param address full address, e.g. "Laurinstraße 5, 39012 Meran Bozen, Italien" - only if the position is an address or street
 * @param postcode postcode
 * @param district district between region and city, e.g. a county or province
 */
public record PlaceDetails(Place place, String address, String postcode, String district) {
    /**
     * Trims the details, blank ones become null.
     *
     * @throws NullPointerException if the place is null
     */
    public PlaceDetails {
        Objects.requireNonNull(place, "place");
        address = clean(address);
        postcode = clean(postcode);
        district = clean(district);
    }

    /**
     * @param place the place
     * @return the place without any details
     */
    public static PlaceDetails of(Place place) {
        return new PlaceDetails(place, null, null, null);
    }

    private static String clean(String text) {
        return text == null || text.isBlank() ? null : text.trim();
    }
}
