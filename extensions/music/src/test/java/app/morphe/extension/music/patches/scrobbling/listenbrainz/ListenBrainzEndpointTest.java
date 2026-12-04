/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package app.morphe.extension.music.patches.scrobbling.listenbrainz;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.BeforeClass;
import org.junit.Test;

import app.morphe.extension.music.patches.lyrics.LyricsTestEnv;
import app.morphe.extension.music.settings.Settings;

public class ListenBrainzEndpointTest {

    @BeforeClass
    public static void bootstrapSettings() {
        LyricsTestEnv.bootstrap();
    }

    @After
    public void resetEndpoint() {
        Settings.LISTENBRAINZ_ENDPOINT_URL.resetToDefault();
    }

    @Test
    public void validEndpointUrls() {
        assertTrue(ListenBrainz.isValidEndpointUrl("https://api.listenbrainz.org/"));
        assertTrue(ListenBrainz.isValidEndpointUrl("https://api.listenbrainz.org"));
        assertTrue(ListenBrainz.isValidEndpointUrl("http://192.168.1.50:9078"));
        assertTrue(ListenBrainz.isValidEndpointUrl("http://localhost:9078/"));
        assertTrue(ListenBrainz.isValidEndpointUrl("https://scrobbler.example.com/api/listenbrainz"));
        assertTrue(ListenBrainz.isValidEndpointUrl("  https://scrobbler.example.com  "));
    }

    @Test
    public void invalidEndpointUrls() {
        assertFalse(ListenBrainz.isValidEndpointUrl(null));
        assertFalse(ListenBrainz.isValidEndpointUrl(""));
        assertFalse(ListenBrainz.isValidEndpointUrl("   "));
        assertFalse(ListenBrainz.isValidEndpointUrl("api.listenbrainz.org"));
        assertFalse(ListenBrainz.isValidEndpointUrl("ftp://api.listenbrainz.org/"));
        assertFalse(ListenBrainz.isValidEndpointUrl("https://"));
    }

    @Test
    public void baseUrlNormalization() {
        assertEquals(ListenBrainz.DEFAULT_BASE_URL, ListenBrainz.getBaseUrl());

        Settings.LISTENBRAINZ_ENDPOINT_URL.save("http://192.168.1.50:9078");
        assertEquals("http://192.168.1.50:9078/", ListenBrainz.getBaseUrl());

        Settings.LISTENBRAINZ_ENDPOINT_URL.save("  https://scrobbler.example.com/lb/  ");
        assertEquals("https://scrobbler.example.com/lb/", ListenBrainz.getBaseUrl());

        Settings.LISTENBRAINZ_ENDPOINT_URL.save("   ");
        assertEquals(ListenBrainz.DEFAULT_BASE_URL, ListenBrainz.getBaseUrl());
    }
}
