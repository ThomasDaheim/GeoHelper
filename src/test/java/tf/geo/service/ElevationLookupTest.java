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

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import org.junit.jupiter.api.Test;
import tf.geo.LatLon;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * SRTM and openrouteservice combined - the cases of GeoTagger's AltitudeEnricherTest, moved with the logic.
 */
class ElevationLookupTest {
    private static final Duration INTERVAL = Duration.ofMillis(1500);
    private static final LatLon A = new LatLon(46.67, 11.16);
    private static final LatLon B = new LatLon(46.5, 11.35);

    private final List<Duration> sleeps = new ArrayList<>();

    // SRTM knows A only
    private static FakeElevationProvider srtm() {
        return new FakeElevationProvider("SRTM", position -> position.equals(A) ? OptionalDouble.of(325.25) : OptionalDouble.empty());
    }

    // openrouteservice knows B only
    private static FakeElevationProvider ors(GeoServiceException... failures) {
        return new FakeElevationProvider("ORS", position -> position.equals(A) ? OptionalDouble.empty() : OptionalDouble.of(262), failures);
    }

    private ElevationLookup.Result lookup(ElevationProvider srtm, ElevationProvider ors, ElevationSource source, LatLon... positions)
            throws InterruptedException {
        return new ElevationLookup(srtm, ors, source, sleeps::add, INTERVAL).lookup(List.of(positions), (done, total) -> { });
    }

    @Test
    void srtmFirstAsksOrsOnlyForGaps() throws InterruptedException {
        final FakeElevationProvider ors = ors();

        final ElevationLookup.Result result = lookup(srtm(), ors, ElevationSource.SRTM_FIRST, A, B);

        // not rounded - that's up to the application
        assertEquals(Map.of(A, 325.25, B, 262.0), result.found());
        assertEquals(List.of(List.of(B)), ors.calls());
    }

    @Test
    void orsFirstAsksSrtmOnlyForGaps() throws InterruptedException {
        final FakeElevationProvider srtm = srtm();

        final ElevationLookup.Result result = lookup(srtm, ors(), ElevationSource.ORS_FIRST, A, B);

        assertEquals(Map.of(A, 325.25, B, 262.0), result.found());
        assertEquals(List.of(List.of(A)), srtm.calls());
    }

    @Test
    void srtmOnlyNeverAsksOrs() throws InterruptedException {
        final ElevationLookup.Result result = lookup(srtm(), null, ElevationSource.SRTM_ONLY, A, B);

        assertEquals(Map.of(A, 325.25), result.found());
        assertEquals(List.of(B), result.notFound());
    }

    @Test
    void orsOnlyNeverAsksSrtm() throws InterruptedException {
        final ElevationLookup.Result result = lookup(null, ors(), ElevationSource.ORS_ONLY, B);

        assertEquals(Map.of(B, 262.0), result.found());
    }

    @Test
    void duplicatePositionsAskedOnce() throws InterruptedException {
        final FakeElevationProvider ors = ors();

        final ElevationLookup.Result result = lookup(srtm(), ors, ElevationSource.SRTM_FIRST, B, B);

        assertEquals(List.of(List.of(B)), ors.calls());
        assertEquals(Map.of(B, 262.0), result.found());
    }

    @Test
    void quotaStopsFurtherBlocks() throws InterruptedException {
        final FakeElevationProvider ors = ors(new GeoServiceException(GeoServiceException.Kind.QUOTA_EXCEEDED, "quota exceeded"));
        final LatLon[] positions = positions(2500);

        final ElevationLookup.Result result = lookup(null, ors, ElevationSource.ORS_ONLY, positions);

        assertEquals(1, ors.calls().size());
        assertEquals(2500, result.failed().size());
        assertEquals("quota exceeded", result.problem());
    }

    @Test
    void orsQuotaKeepsTheSrtmValues() throws InterruptedException {
        final ElevationLookup.Result result = lookup(srtm(), ors(new GeoServiceException(GeoServiceException.Kind.QUOTA_EXCEEDED, "quota exceeded")),
                ElevationSource.SRTM_FIRST, A, B);

        assertEquals(Map.of(A, 325.25), result.found());
        assertEquals(List.of(B), result.failed());
        assertEquals("quota exceeded", result.problem());
    }

    @Test
    void retryableIsRetriedThreeTimes() throws InterruptedException {
        final GeoServiceException busy = new GeoServiceException(GeoServiceException.Kind.RETRYABLE, "busy");

        final ElevationLookup.Result retried = lookup(null, ors(busy, busy, busy), ElevationSource.ORS_ONLY, B);
        assertEquals(List.of(Duration.ofSeconds(1), Duration.ofSeconds(2), Duration.ofSeconds(4)), sleeps);
        assertEquals(Map.of(B, 262.0), retried.found());

        sleeps.clear();
        final ElevationLookup.Result failed = lookup(null, ors(busy, busy, busy, busy), ElevationSource.ORS_ONLY, B);
        assertEquals(List.of(B), failed.failed());
        assertEquals("busy", failed.problem());
    }

    @Test
    void blocksOf1000WithPauseBetween() throws InterruptedException {
        final FakeElevationProvider ors = ors();

        final ElevationLookup.Result result = lookup(null, ors, ElevationSource.ORS_ONLY, positions(2500));

        assertEquals(List.of(1000, 1000, 500), ors.calls().stream().map(List::size).toList());
        assertEquals(List.of(INTERVAL, INTERVAL), sleeps);
        assertEquals(2500, result.found().size());
        assertNull(result.problem());
    }

    @Test
    void unavailableProviderGivesConfigurationProblem() throws InterruptedException {
        final ElevationProvider missing = ElevationProvider.unavailable("openrouteservice", "no key");

        final GeoServiceException ex = assertThrows(GeoServiceException.class, () -> missing.elevations(List.of(B)));
        assertEquals(GeoServiceException.Kind.CONFIGURATION, ex.kind());
        assertEquals("openrouteservice", missing.name());

        final ElevationLookup.Result result = lookup(srtm(), missing, ElevationSource.SRTM_FIRST, A, B);
        assertEquals(Map.of(A, 325.25), result.found());
        assertEquals(List.of(B), result.failed());
        assertEquals("no key", result.problem());
    }

    @Test
    void progressReachesTotal() throws InterruptedException {
        final List<int[]> progress = new ArrayList<>();

        new ElevationLookup(srtm(), ors(), ElevationSource.SRTM_FIRST, sleeps::add, INTERVAL)
                .lookup(List.of(A, B), (done, total) -> progress.add(new int[]{done, total}));

        assertTrue(progress.size() >= 2);
        assertEquals(2, progress.get(progress.size() - 1)[0]);
        assertEquals(2, progress.get(progress.size() - 1)[1]);
    }

    @Test
    void progressReachesTotalWithoutValues() throws InterruptedException {
        // final review of GPXEditor's plan 2a: GeoTagger's progress bar - positions openrouteservice has no value for count
        // as done, like before the move from GeoTagger
        final List<int[]> progress = new ArrayList<>();
        final FakeElevationProvider nothing = new FakeElevationProvider("ORS", position -> OptionalDouble.empty());

        new ElevationLookup(null, nothing, ElevationSource.ORS_ONLY, sleeps::add, INTERVAL)
                .lookup(List.of(A, B), (done, total) -> progress.add(new int[]{done, total}));

        assertEquals(2, progress.get(progress.size() - 1)[0]);
        assertEquals(2, progress.get(progress.size() - 1)[1]);
    }

    @Test
    void threadSleepWaits() throws InterruptedException {
        final long start = System.nanoTime();
        Sleeper.threadSleep().sleep(Duration.ofMillis(20));
        assertTrue(System.nanoTime() - start >= 15_000_000L);
    }

    private static LatLon[] positions(int count) {
        final LatLon[] result = new LatLon[count];
        for (int i = 0; i < count; i++) {
            result[i] = new LatLon(46.0 + i * 0.0001, 11.0);
        }
        return result;
    }
}
