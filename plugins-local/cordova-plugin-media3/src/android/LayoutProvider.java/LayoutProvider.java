package ma.naja7host.cordova.plugin.exoplayer;

import org.json.JSONObject;
import org.json.JSONException;

import android.app.Activity;
import android.graphics.Color;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.TextView;

import androidx.media3.ui.DefaultTimeBar;
import androidx.media3.ui.PlayerView;
import androidx.annotation.OptIn;
import androidx.media3.common.util.UnstableApi;

import com.squareup.picasso.Picasso;

public class LayoutProvider {

    public PlayerView createView(Activity activity, JSONObject controller) {
        PlayerView playerView = new PlayerView(activity);
        playerView.setLayoutParams(new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        playerView.setUseController(true);
        playerView.setControllerAutoShow(controller.optBoolean("controllerAutoShow", true));
        playerView.setControllerHideOnTouch(controller.optBoolean("controllerHideOnTouch", true));
        playerView.setControllerShowTimeoutMs((int) controller.optLong("controllerShowTimeout", 3000));
        playerView.setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING);
        playerView.setKeepScreenOn(true);
        playerView.setUseArtwork(false);
        playerView.setResizeMode(androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FILL);
        playerView.setBackgroundColor(Color.BLACK);
        playerView.setControllerVisibilityListener(new PlayerView.ControllerVisibilityListener() {
            @Override
            public void onVisibilityChanged(int visibility) {
                // Log.d("LayoutProvider", "Controller visibility changed: " + visibility);
            }
        });
        return playerView;
    }

    public ViewGroup getParentLayout(Activity activity, ViewGroup rootLayout, JSONObject controller) {
        ViewGroup parentLayout = rootLayout;
        if (controller.optBoolean("fullscreenPlayer", true)) {
            parentLayout = new FrameLayout(activity);
            parentLayout.setLayoutParams(new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            parentLayout.setBackgroundColor(Color.BLACK);
        }
        return parentLayout;
    }

    public void createControllerView(Activity activity, PlayerView playerView, JSONObject controller) {
        // Create the controller view
        playerView.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
            @Override
            public void onGlobalLayout() {
                playerView.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                // Setup the controller view
                View parentView = playerView.getChildAt(0);
                if (parentView instanceof ViewGroup) {
                    ViewGroup parentLayout = (ViewGroup) parentView;
                    // Find the controller view
                    View controllerView = parentLayout.findViewById(androidx.media3.ui.R.id.exo_controller);
                    if (controllerView instanceof ViewGroup) {
                        ViewGroup controllerLayout = (ViewGroup) controllerView;
                        // Setup the controller view
                        setupButtons(controllerLayout, activity, controller);
                        setupBar(controllerLayout, activity, controller);
                        setupPlaybackSpeedButton(controllerLayout, activity, controller);
                        setupPipButton(controllerLayout, activity, controller);
                        setupSeekButtons(controllerLayout, activity, controller);
                        setupNextButton(controllerLayout, activity, controller);
                        setupSurface(controllerLayout, activity, controller);
                    }
                }
            }
        });
    }

    private void setupButtons(View parentView, Activity activity, JSONObject controller) {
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

    private void setupBar(View parentView, Activity activity, JSONObject controller) {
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

    private void setupSurface(View parentView, Activity activity, JSONObject controller) {
        View surfaceView = findView(parentView, activity, "exo_content_frame");
        if (null != surfaceView) {
            surfaceView.setBackgroundColor(Color.BLACK);
        }
    }

    @OptIn(markerClass = UnstableApi.class)
    private void setupPlaybackSpeedButton(View parentView, Activity activity, JSONObject controller) {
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

    private void setupPipButton(View parentView, Activity activity, JSONObject controller) {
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

    private void setupSeekButtons(View parentView, Activity activity, JSONObject controller) {
        ImageView rewindButton = (ImageView) findView(parentView, activity, "exo_rew");
        ImageView fastForwardButton = (ImageView) findView(parentView, activity, "exo_ffwd");
        if (null != rewindButton) {
            rewindButton.setVisibility(View.GONE);
        }
        if (null != fastForwardButton) {
            fastForwardButton.setVisibility(View.GONE);
        }
    }

    private View findView(View parentView, Activity activity, String viewId) {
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

    private void setupNextButton(View parentView, Activity activity, JSONObject controller) {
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
