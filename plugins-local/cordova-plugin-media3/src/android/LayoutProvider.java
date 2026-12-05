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
import androidx.media3.common.ForwardingPlayer;
import androidx.media3.ui.PlayerView;
import java.lang.String;
import org.json.*;
import com.squareup.picasso.*;
import android.util.Log;

public class LayoutProvider {
    public static final String TAG = "LayoutProvider";

    private static enum Button {
        exo_prev, exo_rew, exo_play, exo_pause, exo_ffwd, exo_next
    }

    public static FrameLayout getMainLayout(Activity activity) {
        FrameLayout layout = new FrameLayout(activity);
        layout.setLayoutParams(new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        layout.setBackgroundColor(Color.BLACK);
        return layout;
    }

    public static PlayerView getExoPlayerView(Activity activity, Configuration config) {
        PlayerView view = new PlayerView(activity);
        view.setLayoutParams(new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        view.setUseController(true);
        view.setShowBuffering(config.showBuffering() ? PlayerView.SHOW_BUFFERING_WHEN_PLAYING : PlayerView.SHOW_BUFFERING_NEVER);
        view.setResizeMode(config.isAspectRatioFillScreen() ? androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FILL : androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT);
        view.setBackgroundColor(Color.BLACK);
        setupController(view, activity, config.getController());
        return view;
    }

    public static LinearLayout getBackgroundLinearLayout(Activity activity) {
        LinearLayout layout = new LinearLayout(activity);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setLayoutParams(new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        layout.setBackgroundColor(Color.TRANSPARENT);
        return layout;
    }

    public static FrameLayout.LayoutParams getDialogLayoutParams(Activity activity, Configuration config) {
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT);
        JSONObject dimensions = config.getDimensions();
        if (dimensions != null) {
            int width = dimensions.optInt("width", FrameLayout.LayoutParams.MATCH_PARENT);
            int height = dimensions.optInt("height", FrameLayout.LayoutParams.MATCH_PARENT);
            params = new FrameLayout.LayoutParams(width, height);
        }
        return params;
    }

    public static void setupController(PlayerView parentView, Activity activity, JSONObject controller) {
        if (controller == null) {
            return;
        }
        setupButtons(parentView, activity, controller);
        setupBar(parentView, activity, controller);
        setupSurface(parentView, activity, controller);
        setupPlaybackSpeedButton(parentView, activity, controller);
        setupPipButton(parentView, activity, controller);
        setupSeekButtons(parentView, activity, controller);
        setupNextButton(parentView, activity, controller);
    }

    private static void setupButtons(PlayerView parentView, Activity activity, JSONObject controller) {
        // Check if the controller has buttons
        if (controller.optBoolean("hideControls", false)) {
            LinearLayout exoButtons = (LinearLayout) findView(parentView, activity, "exo_buttons");
            if (null != exoButtons) {
                exoButtons.setVisibility(View.GONE);
            }
        }
        else if (controller.optBoolean("backButton", false)) {
            LinearLayout exoButtons = (LinearLayout) findView(parentView, activity, "exo_buttons");
            if (null != exoButtons) {
                exoButtons.setVisibility(View.VISIBLE);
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
        if (null != positionView) {
            positionView.setTextColor(Color.WHITE);
        }
        if (null != durationView) {
            durationView.setTextColor(Color.WHITE);
        }
        String streamImage = controller.optString("streamImage");
        String streamTitle = controller.optString("streamTitle");
        String streamDescription = controller.optString("streamDescription");
        if(null != streamImage && null != imageView) {
            Picasso.get().load(streamImage).into(imageView);
        }
        if(null != streamTitle && null != titleView) {
            titleView.setText(streamTitle);
        }
        if (null != subtitleView) {
            if (null != streamDescription && !streamDescription.equals("null")) {
                subtitleView.setText(streamDescription);
            }
            else {
                subtitleView.setVisibility(View.GONE);
            }
        }
        if (controller.optBoolean("hideProgress") && null != timebarView) {
            timebarView.setVisibility(View.GONE);
        }
    }

    private static void setupSurface(PlayerView parentView, Activity activity, JSONObject controller) {
        View surfaceView = findView(parentView, activity, "exo_content_frame");
        if (null != surfaceView) {
            surfaceView.setBackgroundColor(Color.BLACK);
        }
    }

    private static void setupPlaybackSpeedButton(PlayerView parentView, Activity activity, JSONObject controller) {
        TextView playbackSpeedButton = (TextView) findView(parentView, activity, "exo_playback_speed");
        if (null != playbackSpeedButton) {
            playbackSpeedButton.setVisibility(View.GONE);
        }
        else {
            // Create a new playback speed button
            TextView newPlaybackSpeedButton = new TextView(activity);
            newPlaybackSpeedButton.setText("1.0x");
            newPlaybackSpeedButton.setTextColor(Color.WHITE);
            newPlaybackSpeedButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            newPlaybackSpeedButton.setPadding(16, 16, 16, 16);
            newPlaybackSpeedButton.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    // TODO: Implement playback speed change
                }
            });
            // Add the button to the controller view
            if (parentView instanceof ViewGroup) {
                ((ViewGroup) parentView).addView(newPlaybackSpeedButton);
            }
        }
    }

    private static void setupPipButton(PlayerView parentView, Activity activity, JSONObject controller) {
        ImageView pipButton = (ImageView) findView(parentView, activity, "exo_pip");
        if (null != pipButton) {
            pipButton.setVisibility(View.GONE);
        }
        else {
            // Create a new PIP button
            ImageView newPipButton = new ImageView(activity);
            newPipButton.setImageResource(android.R.drawable.ic_menu_more);
            newPipButton.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    // TODO: Implement PIP mode
                }
            });
            // Add the button to the controller view
            if (parentView instanceof ViewGroup) {
                ((ViewGroup) parentView).addView(newPipButton);
            }
        }
    }

    private static void setupSeekButtons(PlayerView parentView, Activity activity, JSONObject controller) {
        ImageView rewindButton = (ImageView) findView(parentView, activity, "exo_rew");
        ImageView fastForwardButton = (ImageView) findView(parentView, activity, "exo_ffwd");
        if (null != rewindButton) {
            rewindButton.setVisibility(View.GONE);
        }
        if (null != fastForwardButton) {
            fastForwardButton.setVisibility(View.GONE);
        }
    }

    private static View findView(View parentView, Activity activity, String viewId) {
        if (null == parentView) {
            return null;
        }
        int resId = activity.getResources().getIdentifier(viewId, "id", activity.getPackageName());
        if (0 == resId) {
            resId = androidx.media3.ui.R.id.exo_controller;
            if (viewId.equals("exo_buttons")) {
                resId = androidx.media3.ui.R.id.exo_bottom_bar;
            } else if (viewId.equals("exo_image")) {
                resId = androidx.media3.ui.R.id.exo_artwork;
            } else if (viewId.equals("exo_title")) {
                resId = androidx.media3.ui.R.id.exo_title;
            } else if (viewId.equals("exo_subtitle")) {
                resId = androidx.media3.ui.R.id.exo_subtitle;
            } else if (viewId.equals("exo_timebar")) {
                resId = androidx.media3.ui.R.id.exo_progress;
            } else if (viewId.equals("exo_position")) {
                resId = androidx.media3.ui.R.id.exo_position;
            } else if (viewId.equals("exo_duration")) {
                resId = androidx.media3.ui.R.id.exo_duration;
            }
        }
        return parentView.findViewById(resId);
    }

    private static void setupNextButton(PlayerView parentView, Activity activity, JSONObject controller) {
        ImageView nextButton = (ImageView) findView(parentView, activity, "exo_next");
        if (null != nextButton) {
            nextButton.setVisibility(View.GONE);
        }
        ImageView prevButton = (ImageView) findView(parentView, activity, "exo_prev");
        if (null != prevButton) {
            prevButton.setVisibility(View.GONE);
        }
        ImageView rewindButton = (ImageView) findView(parentView, activity, "exo_rew");
        if (null != rewindButton) {
            rewindButton.setVisibility(View.GONE);
        }
        ImageView fastForwardButton = (ImageView) findView(parentView, activity, "exo_ffwd");
        if (null != fastForwardButton) {
            fastForwardButton.setVisibility(View.GONE);
        }
    }
}
