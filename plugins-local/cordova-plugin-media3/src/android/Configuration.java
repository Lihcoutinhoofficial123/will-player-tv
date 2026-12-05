/*
 The MIT License (MIT)
 Copyright (c) 2017 Nedim Cholich

 Permission is hereby granted, free of charge, to any person obtaining a copy
 of this software and associated documentation files (the "Software"), to deal
 in the Software without restriction, including without limitation the rights
 to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 copies of the Software, and to permit persons to whom the Software is
 furnished to do so, subject to the following conditions:

 The above copyright notice and this permission notice shall be included in all
 copies or substantial portions of the Software.

 THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 SOFTWARE.
 */
package ma.naja7host.cordova.plugin.exoplayer;

import android.net.*;
import android.view.*;
import org.json.*;

public class Configuration {
    private final JSONObject config;

    public Configuration(JSONObject config) {
        this.config = config;
    }

    public String getUri() {
        return config.optString("url", "");
    }

    public JSONObject getDimensions() {
        return config.optJSONObject("dimensions");
    }

    public String getUserAgent() {
        return config.optString("userAgent", "ExoPlayerPlugin");
    }

    public boolean isAspectRatioFillScreen() {
        return config.optString("aspectRatio", "FIT_SCREEN").equalsIgnoreCase("FILL_SCREEN");
    }

    public boolean isAudioOnly() {
        return config.optBoolean("audioOnly");
    }

    public boolean useInlineView() {
        return config.optBoolean("inlineView", true);
    }

    public boolean autoPlay() {
        return config.optBoolean("autoPlay", true);
    }

    public long getSeekTo() {
        return config.optLong("seekTo", -1);
    }

    public JSONObject getController() {
        return config.optJSONObject("controller");
    }

    public long getHideTimeout() {
        return config.optLong("hideTimeout", 5000);
    }

    public long getForwardTimeMs() {
        return config.optLong("forwardTime", 10000);
    }

    public long getRewindTimeMs() {
        return config.optLong("rewindTime", 10000);
    }

    public String getSubtitleUrl() {
        return config.optString("subtitleUrl", null);
    }

    public long getConnectTimeout() {
        return config.optLong("connectTimeout", 8000);
    }

    public long getReadTimeout() {
        return config.optLong("readTimeout", 8000);
    }

    public int getRetryCount() {
        return config.optInt("retryCount", 0);
    }

    public boolean getShowBuffering() {
        return config.optBoolean("showBuffering", true);
    }
}
