/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/1856
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package app.morphe.extension.music.patches.scrobbling.listenbrainz;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

import app.morphe.extension.music.patches.scrobbling.ScrobbleManager;
import app.morphe.extension.music.settings.Settings;
import app.morphe.extension.shared.Logger;
import app.morphe.extension.shared.Utils;
import app.morphe.extension.shared.requests.Requester;

@SuppressWarnings("unused")
public class ListenBrainz {
    public static final String DEFAULT_BASE_URL = "https://api.listenbrainz.org/";

    private static String getUserAgent() {
        return "Morphe/" + Utils.getPatchesReleaseVersion() + " (YTMusic/" + Utils.getAppVersionName() + ")";
    }

    private static String getClientVersion() {
        return Utils.getPatchesReleaseVersion();
    }

    /**
     * Returns the configured ListenBrainz API base URL, normalized with a trailing slash.
     */
    public static String getBaseUrl() {
        String configured = Settings.LISTENBRAINZ_ENDPOINT_URL.get().trim();
        if (configured.isEmpty()) {
            return DEFAULT_BASE_URL;
        }
        return configured.endsWith("/") ? configured : configured + "/";
    }

    /**
     * Validates that the provided endpoint URL is a valid HTTP or HTTPS URL with a host.
     */
    public static boolean isValidEndpointUrl(String url) {
        if (url == null) {
            return false;
        }
        String trimmed = url.trim();
        if (trimmed.isEmpty()) {
            return false;
        }
        try {
            URL parsed = new URL(trimmed);
            String protocol = parsed.getProtocol();
            String host = parsed.getHost();
            return ("http".equalsIgnoreCase(protocol) || "https".equalsIgnoreCase(protocol))
                    && host != null && !host.isBlank();
        } catch (Exception ex) {
            return false;
        }
    }
    
    public static class TokenValidation {
        public boolean valid;
        public String userName;
        public String message;
    }

    /**
     * Synchronously validates the provided user token.
     * Must be called from a background thread.
     */
    public static TokenValidation validateToken(String token) throws Exception {
        Utils.verifyOffMainThread();
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("User token is missing or blank");
        }
        HttpURLConnection conn = Requester.openConnection(getBaseUrl() + "1/validate-token");
        conn.setRequestMethod("GET");
        conn.setRequestProperty("User-Agent", getUserAgent());
        conn.setRequestProperty("Authorization", "Token " + token);
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(10000);

        final int code = conn.getResponseCode();
        if (code == Requester.HTTP_STATUS_CODE_SUCCESS) {
            String response = Requester.parseString(conn);
            JSONObject root = new JSONObject(response);
            TokenValidation validation = new TokenValidation();
            validation.valid = root.optBoolean("valid");
            validation.userName = root.optString("user_name");
            validation.message = root.optString("message");
            return validation;
        }

        TokenValidation validation = new TokenValidation();
        validation.valid = false;
        validation.message = "HTTP error " + code;
        return validation;
    }

    /**
     * Submits a scrobble asynchronously on a background thread.
     */
    public static void scrobbleAsync(String artist, String track, long timestamp,
                                     String songId, String album, int duration) {
        String token = Settings.LISTENBRAINZ_USER_TOKEN.get();
        if (token.isBlank()) {
            Logger.printDebug(() -> "Cannot scrobble, token not set or invalid");
            return;
        }
        ScrobbleManager.getInstance().runOnBackgroundThread(() -> {
            try {
                String effectiveAlbum = ScrobbleManager.getEffectiveAlbum(artist, track, album);
                JSONObject req = new JSONObject();
                req.put("listen_type", "single");

                JSONObject payload = new JSONObject();
                payload.put("listened_at", timestamp);
                payload.put("track_metadata", createTrackMetadata(artist, track, songId, effectiveAlbum, duration));

                JSONArray payloadArray = new JSONArray();
                payloadArray.put(payload);
                req.put("payload", payloadArray);

                String jsonBody = req.toString();
                if (postRequest("1/submit-listens", token, jsonBody)) {
                    Logger.printDebug(() -> "Successfully scrobbled: '" + track + "' by: " + artist);
                }
            } catch (Exception ex) {
                Logger.printException(() -> "ListenBrainz scrobble failure", ex);
            }
        });
    }

    /**
     * Updates the Now Playing status asynchronously on a background thread.
     */
    public static void updateNowPlayingAsync(String artist, String track,
                                             String songId, String album, int duration) {
        String token = Settings.LISTENBRAINZ_USER_TOKEN.get();
        if (token.isBlank()) {
            Logger.printDebug(() -> "Cannot update Now Playing, token not set or invalid");
            return;
        }
        ScrobbleManager.getInstance().runOnBackgroundThread(() -> {
            try {
                String effectiveAlbum = ScrobbleManager.getEffectiveAlbum(artist, track, album);
                JSONObject req = new JSONObject();
                req.put("listen_type", "playing_now");

                JSONObject payload = new JSONObject();
                payload.put("track_metadata", createTrackMetadata(artist, track, songId, effectiveAlbum, duration));

                JSONArray payloadArray = new JSONArray();
                payloadArray.put(payload);
                req.put("payload", payloadArray);

                String jsonBody = req.toString();
                postRequest("1/submit-listens?return_msid=true", token, jsonBody);
                Logger.printDebug(() -> "Updated Now Playing status to '" + track + "'");
            } catch (Exception ex) {
                Logger.printException(() -> "Now Playing update failure", ex);
            }
        });
    }

    private static JSONObject createTrackMetadata(String artist, String track,
                                                     String songId, String album, int duration) throws Exception {
        JSONObject metadata = new JSONObject();
        metadata.put("artist_name", artist);
        metadata.put("track_name", track);
        if (album != null && !album.isBlank()) {
            metadata.put("release_name", album);
        }

        JSONObject info = new JSONObject();
        if (duration > 0) {
            info.put("duration_ms", (long) duration * 1000);
        }
        if (songId != null && !songId.isBlank()) {
            info.put("origin_url", "https://music.youtube.com/watch?v=" + songId);
        }
        info.put("submission_client", "Morphe");
        info.put("submission_client_version", getClientVersion());
        
        metadata.put("additional_info", info);
        return metadata;
    }

    private static boolean postRequest(String path, String token, String jsonBody) throws Exception {
        Utils.verifyOffMainThread();
        byte[] jsonBodyBytes = jsonBody.getBytes(StandardCharsets.UTF_8);

        HttpURLConnection conn = Requester.openConnection(getBaseUrl() + path);
        conn.setRequestMethod("POST");
        conn.setRequestProperty("User-Agent", getUserAgent());
        conn.setRequestProperty("Authorization", "Token " + token);
        conn.setRequestProperty("Content-Type", "application/json");
        conn.setFixedLengthStreamingMode(jsonBodyBytes.length);
        conn.setDoOutput(true);
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(10000);

        try (OutputStream os = conn.getOutputStream()) {
            os.write(jsonBodyBytes);
        }

        final int code = conn.getResponseCode();
        if (code == Requester.HTTP_STATUS_CODE_SUCCESS) {
            return true;
        }
        String errResponse = Requester.parseErrorStringAndDisconnect(conn);
        Logger.printException(() -> "ListenBrainz server returned code: " + code + ". Response: " + errResponse);
        return false;
    }
}
