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
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalDouble;
import java.util.function.BiConsumer;
import tf.geo.LatLon;

/**
 * Looks up the elevations of positions from two sources - local SRTM tiles and openrouteservice - in the order of an
 * {@link ElevationSource}: each position once, the second source only for the gaps of the first; openrouteservice in
 * blocks of {@link OpenRouteServiceElevationProvider#BLOCK_SIZE} with a pause between them and retries with growing
 * waits. Moved from GeoTagger's AltitudeEnricher so that GPXEditor uses the same logic. Blocks while waiting - run it
 * in a background thread for many positions.
 */
public final class ElevationLookup {
    // waits before the 1st, 2nd and 3rd retry of a temporary problem
    private static final List<Duration> RETRY_WAITS = List.of(Duration.ofSeconds(1), Duration.ofSeconds(2), Duration.ofSeconds(4));

    private final ElevationProvider srtm;
    private final ElevationProvider ors;
    private final ElevationSource source;
    private final Sleeper sleeper;
    private final Duration orsInterval;

    /**
     * What a lookup found.
     *
     * @param found elevation per position found, in meters, not rounded
     * @param notFound positions none of the asked sources has a value for
     * @param failed positions that couldn't be looked up because of a problem
     * @param problem message of the first problem, null if there was none
     */
    public record Result(Map<LatLon, Double> found, List<LatLon> notFound, List<LatLon> failed, String problem) {
    }

    /**
     * @param srtm local SRTM tiles - may be null if the source doesn't use them
     * @param ors openrouteservice - may be null if the source doesn't use it
     * @param source which of the two to ask in which order
     * @param sleeper waits between requests
     * @param orsInterval pause between two requests to openrouteservice
     */
    public ElevationLookup(ElevationProvider srtm, ElevationProvider ors, ElevationSource source, Sleeper sleeper, Duration orsInterval) {
        this.source = Objects.requireNonNull(source);
        this.srtm = source.usesSrtm() ? Objects.requireNonNull(srtm) : null;
        this.ors = source.usesOrs() ? Objects.requireNonNull(ors) : null;
        this.sleeper = Objects.requireNonNull(sleeper);
        this.orsInterval = Objects.requireNonNull(orsInterval);
    }

    /**
     * @param positions positions to look up - duplicates are asked once
     * @param progress called with (positions done, positions in total) after each source and each openrouteservice block
     * @return elevations found, positions without elevation and failed positions
     * @throws InterruptedException if the thread was interrupted while waiting
     */
    public Result lookup(List<LatLon> positions, BiConsumer<Integer, Integer> progress) throws InterruptedException {
        final List<LatLon> distinct = new ArrayList<>(new LinkedHashSet<>(positions));
        final int total = distinct.size();
        final Map<LatLon, Double> found = new LinkedHashMap<>();
        final List<LatLon> failed = new ArrayList<>();
        final String[] problem = {null};

        List<LatLon> open = distinct;
        final List<ElevationProvider> order = source == ElevationSource.ORS_FIRST || source == ElevationSource.ORS_ONLY
                ? listOf(ors, srtm) : listOf(srtm, ors);
        for (ElevationProvider provider : order) {
            if (open.isEmpty()) {
                break;
            }
            open = provider == ors ? askOrs(open, found, failed, problem, total, progress) : askSrtm(open, found, failed, problem, total, progress);
        }
        return new Result(found, open, failed, problem[0]);
    }

    private static List<ElevationProvider> listOf(ElevationProvider first, ElevationProvider second) {
        final List<ElevationProvider> result = new ArrayList<>();
        if (first != null) {
            result.add(first);
        }
        if (second != null) {
            result.add(second);
        }
        return result;
    }

    // local files - a failure here is a broken tile folder, not worth retrying
    private List<LatLon> askSrtm(List<LatLon> open, Map<LatLon, Double> found, List<LatLon> failed, String[] problem,
            int total, BiConsumer<Integer, Integer> progress) {
        List<LatLon> missing;
        try {
            missing = collect(open, srtm.elevations(open), found);
        } catch (GeoServiceException ex) {
            remember(problem, ex);
            // the other source may still know them - only if there is none they count as failed
            missing = open;
            if (!source.usesOrs() || source == ElevationSource.ORS_FIRST) {
                failed.addAll(open);
                missing = List.of();
            }
        }
        // like GeoTagger's AltitudeEnricher before the move: as first source the values found, as second source all done
        progress.accept(source == ElevationSource.ORS_FIRST ? total : found.size(), total);
        return missing;
    }

    private List<LatLon> askOrs(List<LatLon> open, Map<LatLon, Double> found, List<LatLon> failed, String[] problem,
            int total, BiConsumer<Integer, Integer> progress) throws InterruptedException {
        final List<LatLon> missing = new ArrayList<>();
        final List<LatLon> orsFailed = new ArrayList<>();
        // each asked position counts as done, with or without value - like GeoTagger's AltitudeEnricher before the move
        int done = total - open.size();
        boolean stopped = false;
        for (int start = 0; start < open.size(); start += OpenRouteServiceElevationProvider.BLOCK_SIZE) {
            final List<LatLon> block = open.subList(start, Math.min(start + OpenRouteServiceElevationProvider.BLOCK_SIZE, open.size()));
            if (stopped) {
                orsFailed.addAll(block);
                continue;
            }
            if (start > 0) {
                sleeper.sleep(orsInterval);
            }
            try {
                missing.addAll(collect(block, request(block), found));
            } catch (GeoServiceException ex) {
                orsFailed.addAll(block);
                remember(problem, ex);
                // further blocks would fail the same way - quota, key, or a problem that lasted through all retries
                stopped = ex.kind() != GeoServiceException.Kind.FAILED;
            }
            done += block.size();
            progress.accept(done, total);
        }
        if (source == ElevationSource.ORS_FIRST) {
            // SRTM may still know the positions openrouteservice couldn't answer
            missing.addAll(orsFailed);
        } else {
            failed.addAll(orsFailed);
        }
        return missing;
    }

    private static void remember(String[] problem, GeoServiceException ex) {
        if (problem[0] == null) {
            problem[0] = ex.getMessage();
        }
    }

    // with retries of temporary problems
    private List<OptionalDouble> request(List<LatLon> block) throws GeoServiceException, InterruptedException {
        for (int retry = 0; ; retry++) {
            try {
                return ors.elevations(block);
            } catch (GeoServiceException ex) {
                if (ex.kind() != GeoServiceException.Kind.RETRYABLE || retry >= RETRY_WAITS.size()) {
                    throw ex;
                }
                sleeper.sleep(RETRY_WAITS.get(retry));
            }
        }
    }

    // the values found go into found, the positions without value are returned
    private static List<LatLon> collect(List<LatLon> asked, List<OptionalDouble> values, Map<LatLon, Double> found) {
        final List<LatLon> missing = new ArrayList<>();
        for (int i = 0; i < asked.size(); i++) {
            final OptionalDouble value = values.get(i);
            if (value.isPresent()) {
                found.put(asked.get(i), value.getAsDouble());
            } else {
                missing.add(asked.get(i));
            }
        }
        return missing;
    }
}
