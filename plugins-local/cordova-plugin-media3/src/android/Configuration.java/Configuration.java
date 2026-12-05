package ma.naja7host.cordova.plugin.exoplayer;

import org.json.JSONObject;
import org.json.JSONException;

import android.app.Activity;
import android.content.res.Configuration;
import android.net.Uri;
import android.view.View;

public class Configuration {
    public boolean hideBlackBars = true;
    public boolean hideTimeout = false;
    public long hideTimeoutDuration = 3000;
    public boolean streamTitle = true;
    public boolean streamImage = true;
    public boolean streamDescription = true;
    public boolean hideControls = false;
    public boolean controllerAutoShow = true;
    public boolean controllerHideOnTouch = true;
    public boolean backButton = false;
    public boolean immersiveMode = true;
    public boolean fullscreenPlayer = true;
    public boolean hideProgress = false;
    public String userAgent = null;
    public String customHeaders = null;
    public int controllerTimeout = 0;
    public boolean seekBarIncrements = false;
    public int seekBarIncrementMs = 0;

    public Configuration() {
        // Default constructor
    }

    public Configuration(JSONObject options) throws JSONException {
        if (null != options) {
            this.hideBlackBars = options.optBoolean("hideBlackBars", this.hideBlackBars);
            this.hideTimeout = options.optBoolean("hideTimeout", this.hideTimeout);
            this.hideTimeoutDuration = options.optLong("hideTimeoutDuration", this.hideTimeoutDuration);
            this.streamTitle = options.optBoolean("streamTitle", this.streamTitle);
            this.streamImage = options.optBoolean("streamImage", this.streamImage);
            this.streamDescription = options.optBoolean("streamDescription", this.streamDescription);
            this.hideControls = options.optBoolean("hideControls", this.hideControls);
            this.controllerAutoShow = options.optBoolean("controllerAutoShow", this.controllerAutoShow);
            this.controllerHideOnTouch = options.optBoolean("controllerHideOnTouch", this.controllerHideOnTouch);
            this.backButton = options.optBoolean("backButton", this.backButton);
            this.immersiveMode = options.optBoolean("immersiveMode", this.immersiveMode);
            this.fullscreenPlayer = options.optBoolean("fullscreenPlayer", this.fullscreenPlayer);
            this.hideProgress = options.optBoolean("hideProgress", this.hideProgress);
            this.seekBarIncrements = options.optBoolean("seekBarIncrements", this.seekBarIncrements);
            this.seekBarIncrementMs = options.optInt("seekBarIncrementMs", this.seekBarIncrementMs);
            this.userAgent = options.optString("userAgent", this.userAgent);
            this.customHeaders = options.optString("customHeaders", this.customHeaders);
        }
    }
}
