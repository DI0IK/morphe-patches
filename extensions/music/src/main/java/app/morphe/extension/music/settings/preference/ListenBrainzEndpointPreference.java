/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package app.morphe.extension.music.settings.preference;

import static app.morphe.extension.shared.StringRef.str;

import android.content.Context;
import android.util.AttributeSet;

import app.morphe.extension.music.patches.scrobbling.listenbrainz.ListenBrainz;
import app.morphe.extension.shared.Utils;
import app.morphe.extension.shared.settings.preference.ResettableEditTextPreference;

/**
 * ListenBrainz API endpoint URL preference that validates HTTP/HTTPS URLs before saving.
 */
@SuppressWarnings({"unused", "deprecation"})
public class ListenBrainzEndpointPreference extends ResettableEditTextPreference {

    public ListenBrainzEndpointPreference(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
    }

    public ListenBrainzEndpointPreference(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    public ListenBrainzEndpointPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public ListenBrainzEndpointPreference(Context context) {
        super(context);
    }

    @Override
    protected boolean callChangeListener(Object newValue) {
        if (!ListenBrainz.isValidEndpointUrl(String.valueOf(newValue))) {
            Utils.showToastShort(str("morphe_music_listenbrainz_endpoint_url_invalid"));
            return false;
        }
        return super.callChangeListener(newValue);
    }
}
