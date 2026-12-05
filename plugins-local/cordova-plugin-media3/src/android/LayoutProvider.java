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

import android.app.*;
import android.graphics.*;
import android.util.*;
import android.view.*;
import android.widget.*;
import androidx.media3.common.ForwardingPlayer;
import androidx.media3.ui.*;
import java.lang.String;
import org.json.*;
import com.squareup.picasso.*;
import android.util.Log;

public class LayoutProvider {
    public static final String TAG = "LayoutProvider";

    private enum BUTTON {
        exo_prev, exo_rew, exo_play, exo_pause, exo_ffwd, exo_next
    }

    public static FrameLayout getMainLayout(Activity activity) {
        FrameLayout layout = new FrameLayout(activity);
        layout.setLayoutParams(new LinearLayout.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT));
        layout.setKeepScreenOn(true);
        return layout;
    }

    public static PlayerView getExoPlayerView(Activity activity, Configuration config) {
        PlayerView view = new PlayerView(activity);
        view.setLayoutParams(new LinearLayout.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT));
        if (config.isAspectRatioFillScreen()) {
            view.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FILL);
        }
        view.setShowMultiWindowTimeBar(true);
        view.setControllerHideOnTouch(true);
        view.setControllerShowTimeoutMs((int) config.getHideTimeout());
        setupController(view, activity, config.getController());
        return view;
    }

    public static void setupController(PlayerView parentView, Activity activity, JSONObject controller) {
        if (controller != null) {
            parentView.setUseController(true);
            setupButtons(parentView, activity, controller);
            setupBar(parentView, activity, controller);
            setupBuffering(parentView, activity, controller);
        }
        else {
            parentView.setUseController(false);
        }
    }

    private static void setupButtons(PlayerView parentView, Activity activity, JSONObject controller) {
        String packageName = activity.getPackageName();
        int buttonsColor = Color.parseColor(controller.optString("buttonsColor", "#FFFFFF"));
        JSONObject buttonsConfig = controller.optJSONObject("controlIcons");
        if (buttonsConfig != null) {
            for (BUTTON button : BUTTON.values()) {
                ImageButton imageButton = (ImageButton) findView(parentView, activity, button.toString());
                if (imageButton != null) {
                    String iconUrl = buttonsConfig.optString(button.toString(), null);
                    if (iconUrl != null && !iconUrl.isEmpty()) {
                        Picasso.get().load(iconUrl).into(imageButton);
                    }
                    else {
                        imageButton.setColorFilter(buttonsColor);
                    }
                }
            }
        }
        else {
            LinearLayout exoButtons = (LinearLayout) findView(parentView, activity, "exo_buttons");
            if (null != exoButtons) {
                exoButtons.setVisibility(View.GONE);
            }
        }
    }

    private static void setupBar(PlayerView parentView, Activity activity, JSONObject controller) {
        String streamTitle = controller.optString("streamTitle", null);
        String streamDescription = controller.optString("streamDescription", null);
        String streamImage = controller.optString("streamImage", null);
        int textColor = Color.parseColor(controller.optString("textColor", "#FFFFFF"));
        ImageView imageView = (ImageView) findView(parentView, activity, "exo_image");
        TextView titleView = (TextView) findView(parentView, activity, "exo_title");
        TextView subtitleView = (TextView) findView(parentView, activity, "exo_subtitle");
        View timebarView = findView(parentView, activity, "exo_timebar");
        TextView positionView = null;
        TextView durationView = null;
        if (null != timebarView) {
            positionView = (TextView) findView(timebarView, activity, "exo_position");
            durationView = (TextView) findView(timebarView, activity, "exo_duration");
        }

        if (null != titleView) {
            titleView.setTextColor(textColor);
        }
        if (null != subtitleView) {
            subtitleView.setTextColor(textColor);
        }
        if (null != positionView) {
            positionView.setTextColor(textColor);
        }
        if (null != durationView) {
            durationView.setTextColor(textColor);
        }
        if(null != streamImage && null != imageView) {
            Picasso.get().load(streamImage).into(imageView);
        }
        if(null != streamTitle && null != titleView) {
            titleView.setText(streamTitle);
        }
        if (null != subtitleView) {
            if (null != streamDescription && !streamDescription.equals("null")) { // TODO: Why are we getting string "null" here?
                subtitleView.setText(streamDescription);
            }
            else {
                subtitleView.setVisibility(View.GONE);
            }
        }
        if (controller.optBoolean("hideProgress")) {
            if (null != timebarView) {
                timebarView.setVisibility(View.GONE);
            }
        }
        else {
            if (controller.optBoolean("hidePosition", false)) {
                if (null != positionView) {
                    positionView.setVisibility(View.GONE);
                }
            }
            if (controller.optBoolean("hideDuration", false)) {
                if (null != durationView) {
                    durationView.setVisibility(View.GONE);
                }
            }
        }
    }

    private static void setupBuffering(PlayerView parentView, Activity activity, JSONObject controller) {
        int bufferingColor = Color.parseColor(controller.optString("bufferingColor", "#FFFFFF"));
        ProgressBar bufferingView = (ProgressBar) findView(parentView, activity, "exo_buffering");
        if (null != bufferingView) {
            bufferingView.getIndeterminateDrawable().setColorFilter(bufferingColor, PorterDuff.Mode.SRC_IN);
        }
    }

    public static void setBufferingVisibility(PlayerView parentView, Activity activity, boolean visible) {
        ProgressBar bufferingView = (ProgressBar) findView(parentView, activity, "exo_buffering");
        if (null != bufferingView) {
            bufferingView.setVisibility(visible ? View.VISIBLE : View.GONE);
        }
    }

    private static View findView(View view, Activity activity, String name) {
        if (null == view) {
            return null;
        }
        int viewId = activity.getResources().getIdentifier(name, "id", activity.getPackageName());
        return view.findViewById(viewId);
    }

    public static WindowManager.LayoutParams getDialogLayoutParams(Activity activity, Configuration config, Dialog dialog) {
        WindowManager.LayoutParams params = new WindowManager.LayoutParams();
        params.copyFrom(dialog.getWindow().getAttributes());
        JSONObject dimensions = config.getDimensions();
        if (dimensions != null) {
            int width = dimensions.optInt("width", -1);
            int height = dimensions.optInt("height", -1);
            if (width > 0) {
                params.width = (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, width, activity.getResources().getDisplayMetrics());
            }
            else {
                params.width = WindowManager.LayoutParams.MATCH_PARENT;
            }
            if (height > 0) {
                params.height = (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, height, activity.getResources().getDisplayMetrics());
            }
            else {
                params.height = WindowManager.LayoutParams.MATCH_PARENT;
            }
        }
        else {
            params.width = WindowManager.LayoutParams.MATCH_PARENT;
            params.height = WindowManager.LayoutParams.MATCH_PARENT;
        }
        return params;
    }

    public static LinearLayout getBackgroundLinearLayout(Activity activity) {
        LinearLayout layout = new LinearLayout(activity);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT));
        return layout;
    }
}
