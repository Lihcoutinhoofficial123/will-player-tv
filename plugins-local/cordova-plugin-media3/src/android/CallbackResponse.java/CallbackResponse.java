package ma.naja7host.cordova.plugin.exoplayer;

import org.apache.cordova.CallbackContext;
import org.apache.cordova.PluginResult;

/**
 * Class to wrap the callback context
 */
public class CallbackResponse {

    private CallbackContext callbackContext;

    public CallbackResponse(CallbackContext callbackContext) {
        this.callbackContext = callbackContext;
    }

    public void sendPluginResult(PluginResult pluginResult, boolean keepCallback) {
        if (null != this.callbackContext) {
            pluginResult.setKeepCallback(keepCallback);
            this.callbackContext.sendPluginResult(pluginResult);
        }
    }

    public void success() {
        if (null != this.callbackContext) {
            this.callbackContext.success();
        }
    }

    public void success(String message) {
        if (null != this.callbackContext) {
            this.callbackContext.success(message);
        }
    }

    public void success(int message) {
        if (null != this.callbackContext) {
            this.callbackContext.success(message);
        }
    }

    public void error() {
        if (null != this.callbackContext) {
            this.callbackContext.error(0);
        }
    }

    public void error(int message) {
        if (null != this.callbackContext) {
            this.callbackContext.error(message);
        }
    }

    public void error(String message) {
        if (null != this.callbackContext) {
            this.callbackContext.error(message);
        }
    }
}
