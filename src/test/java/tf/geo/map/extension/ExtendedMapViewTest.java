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
package tf.geo.map.extension;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import javafx.application.Platform;
import javafx.scene.Scene;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import tf.geo.map.LeafletMapView;
import tf.geo.map.MapCallback;
import tf.geo.map.MapConfig;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * An application extends the map like GPXEditor's TrackMap (plan 3a, task 3): own scripts and styles in the hook,
 * own callback methods - from another package, so only the protected API is used.
 */
public class ExtendedMapViewTest {
    /**
     * Callback with an own method for the extension.
     */
    public static final class TestCallback extends MapCallback {
        private final List<String> pings = new ArrayList<>();

        /**
         * Called by testPing() of extension.js.
         *
         * @param message what the script sends
         */
        public void ping(String message) {
            pings.add(message);
        }
    }

    /**
     * Map with own scripts and styles.
     */
    private static final class TestMapView extends LeafletMapView {
        private final List<String> hookCalls = new ArrayList<>();

        TestMapView(TestCallback callback) {
            super(callback);
        }

        @Override
        protected void onMapCreated() {
            hookCalls.add(execScript("typeof geoUpdateMarkers") + " ready=" + isReady());
            runScript(ExtendedMapViewTest.class, "/tf/geo/map/test/extension.js");
            addStyle(ExtendedMapViewTest.class, "/tf/geo/map/test/extension.css");
        }

        Object script(String script) {
            return execScript(script);
        }
    }

    @BeforeAll
    static void startFx() {
        try {
            Platform.startup(() -> { });
        } catch (IllegalStateException alreadyStarted) {
            // started by an earlier test class
        }
        Platform.setImplicitExit(false);
    }

    private static <T> T onFx(Callable<T> work) {
        final CompletableFuture<T> result = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                result.complete(work.call());
            } catch (Exception | Error ex) {
                result.completeExceptionally(ex);
            }
        });
        try {
            return result.get(30, TimeUnit.SECONDS);
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static void display(TestMapView map) {
        try {
            onFx(() -> map.displayMap(MapConfig.defaults())).get(30, TimeUnit.SECONDS);
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static TestMapView readyMap(TestCallback callback) {
        final TestMapView map = onFx(() -> {
            final TestMapView view = new TestMapView(callback);
            new Scene(view, 800, 600);
            return view;
        });
        display(map);
        return map;
    }

    @Test
    void hookRunsAfterGeoMapBeforeReady() {
        final TestMapView map = readyMap(new TestCallback());
        assertEquals(List.of("function ready=false"), map.hookCalls);
    }

    @Test
    void ownScriptsAndStyles() {
        final TestMapView map = readyMap(new TestCallback());
        assertEquals(Boolean.TRUE, onFx(() -> map.script("testExtensionLoaded")));
        assertEquals("rgb(1, 2, 3)", onFx(() -> map.script("var e = document.createElement('div'); e.className = 'test-extension';"
                + " document.body.appendChild(e); getComputedStyle(e).color")));
    }

    @Test
    void ownCallbackMethodsReachable() {
        final TestCallback callback = new TestCallback();
        final TestMapView map = readyMap(callback);
        onFx(() -> map.script("testPing()"));
        assertEquals(List.of("pong"), callback.pings);
    }

    @Test
    void hookRunsOncePerPage() {
        final TestMapView map = readyMap(new TestCallback());
        display(map);
        assertEquals(2, map.hookCalls.size());
        assertEquals(Boolean.TRUE, onFx(() -> map.script("testExtensionLoaded")));
    }
}
