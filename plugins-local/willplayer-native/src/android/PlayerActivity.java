package com.willplayer.nativeplayer;

import android.app.Activity;
import android.app.AppOpsManager;
import android.app.PictureInPictureParams;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Rational;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;

import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.Timeline;
import androidx.media3.common.TrackSelectionOverride;
import androidx.media3.common.TrackSelectionParameters;
import androidx.media3.common.Tracks;
import androidx.media3.common.VideoSize;
import androidx.media3.datasource.DataSource;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.exoplayer.ExoPlaybackException;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.PlayerView;

import org.json.JSONObject;

/**
 * A tela do player nativo do Will Player TV: uma Activity de tela cheia
 * de verdade, por cima do app, com Media3 ExoPlayer + PlayerView.
 *
 * Desenho simples e padrao (o contrario do plugin antigo, baseado em
 * Dialog, que crashava / tocava sem imagem / abria e fechava sozinho):
 *  - o video e a superficie sao da propria Activity — sem WebView
 *    transparente, sem Dialog, sem truque de z-index;
 *  - fecha SOMENTE com o Voltar (onBackPressed -> finish) ou quando o
 *    JS chama close() no plugin (que chama finish() aqui);
 *  - ao fechar, devolve a posicao/duracao finais num TIMEUPDATE final
 *    seguido do STOP_EVENT — e assim que o app salva o
 *    "continuar assistindo", igual ao fluxo antigo;
 *  - o controlador e o padrao do PlayerView (play/pause, barra de
 *    busca, menu de faixas de audio/legenda do proprio PlayerView);
 *  - PiP de verdade no nivel da Activity: supportsPictureInPicture no
 *    manifesto (plugin.xml), createPIPMode usando o retorno real de
 *    enterPictureInPictureMode(), e onUserLeaveHint entrando na
 *    janelinha quando o usuario sai do app com o video tocando.
 */
public class PlayerActivity extends Activity {

    public static final String EXTRA_URL = "wp_url";
    public static final String EXTRA_USER_AGENT = "wp_user_agent";
    public static final String EXTRA_SEEK_TO = "wp_seek_to";
    public static final String EXTRA_AUTO_PLAY = "wp_auto_play";
    public static final String EXTRA_TITLE = "wp_title";
    public static final String EXTRA_ASPECT = "wp_aspect";

    private ExoPlayer player;
    private PlayerView playerView;
    private Handler timeHandler;
    private Runnable timeRunnable;
    private boolean stopSent = false;

    /* ------------------------------------------------------------------ */
    /* Ciclo de vida                                                       */
    /* ------------------------------------------------------------------ */

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        applyFullscreen();

        playerView = new PlayerView(this);
        playerView.setUseController(true);
        playerView.setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING);
        playerView.setKeepScreenOn(true);
        setContentView(playerView);

        PlayerSession.activity = this;
        PlayerSession.resetSnapshot();

        buildPlayer();
        loadFromIntent(getIntent());
        startTimeUpdates();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        stopSent = false;
        loadFromIntent(intent);
    }

    @Override
    public void onBackPressed() {
        // Unico gesto que fecha a tela (alem do close() vindo do JS):
        // entrega a posicao final + STOP_EVENT e termina a Activity.
        emitFinalAndStop();
        finish();
    }

    @Override
    protected void onDestroy() {
        stopTimeUpdates();
        if (player != null) {
            updateSnapshot();
            try { player.release(); } catch (Exception ignored) {}
            player = null;
        }
        // Se a Activity morreu sem passar pelo Voltar (ex.: close() do JS
        // chamou finish() direto), o STOP_EVENT sai daqui — uma vez so.
        emitFinalAndStop();
        if (PlayerSession.activity == this) PlayerSession.activity = null;
        super.onDestroy();
    }

    @Override
    public void onUserLeaveHint() {
        super.onUserLeaveHint();
        // Usuario apertou Home/recents com o video tocando: entra na
        // janelinha (se o aparelho/app permitir). Sem video tocando, nao.
        if (player != null && player.isPlaying()) {
            enterPipInternal();
        }
    }

    @Override
    public void onPictureInPictureModeChanged(boolean isInPictureInPictureMode, Configuration newConfig) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig);
        // Na janelinha os controles somem (o sistema mostra os dele).
        if (playerView != null) playerView.setUseController(!isInPictureInPictureMode);
    }

    private void applyFullscreen() {
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            getWindow().setDecorFitsSystemWindows(false);
            WindowInsetsController controller = getWindow().getInsetsController();
            if (controller != null) {
                controller.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                controller.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        } else {
            getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                    WindowManager.LayoutParams.FLAG_FULLSCREEN);
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        }
    }

    /* ------------------------------------------------------------------ */
    /* Player                                                              */
    /* ------------------------------------------------------------------ */

    private void buildPlayer() {
        DefaultRenderersFactory renderersFactory = new DefaultRenderersFactory(this)
                .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER);
        player = new ExoPlayer.Builder(this)
                .setRenderersFactory(renderersFactory)
                .build();
        player.setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build(), true);
        player.setWakeMode(C.WAKE_MODE_NETWORK);
        player.addListener(new Player.Listener() {
            @Override
            public void onPlaybackStateChanged(int playbackState) {
                updateSnapshot();
                PlayerSession.emit(stateEvent());
            }

            @Override
            public void onTimelineChanged(Timeline timeline, int reason) {
                updateSnapshot();
                PlayerSession.emit(timelineEvent(timeline));
            }

            @Override
            public void onVideoSizeChanged(VideoSize videoSize) {
                updateSnapshot();
            }

            @Override
            public void onPlayerError(PlaybackException error) {
                updateSnapshot();
                PlayerSession.emit(errorEvent(error));
            }
        });
        playerView.setPlayer(player);
    }

    private void loadFromIntent(Intent intent) {
        if (player == null || intent == null) return;
        String url = intent.getStringExtra(EXTRA_URL);
        if (url == null || url.length() == 0) return;
        String userAgent = intent.getStringExtra(EXTRA_USER_AGENT);
        long seekTo = intent.getLongExtra(EXTRA_SEEK_TO, 0);
        boolean autoPlay = intent.getBooleanExtra(EXTRA_AUTO_PLAY, true);
        setResizeMode(intent.getStringExtra(EXTRA_ASPECT));

        DataSource.Factory dataSourceFactory = new DefaultHttpDataSource.Factory()
                .setUserAgent(userAgent != null && userAgent.length() > 0 ? userAgent : "WillPlayerTV")
                .setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(15000)
                .setReadTimeoutMs(30000);

        MediaItem.Builder itemBuilder = new MediaItem.Builder().setUri(url);
        String mime = mimeTypeFor(url);
        if (mime != null) itemBuilder.setMimeType(mime);
        MediaItem mediaItem = itemBuilder.build();

        DefaultMediaSourceFactory mediaSourceFactory = new DefaultMediaSourceFactory(this)
                .setDataSourceFactory(dataSourceFactory);
        player.setMediaSource(mediaSourceFactory.createMediaSource(mediaItem));
        player.prepare();
        if (seekTo > 0) player.seekTo(seekTo);
        player.setPlayWhenReady(autoPlay);
        updateSnapshot();
    }

    /** Ajuda o Media3 a escolher a fonte certa mesmo quando a URL do
     *  servidor nao termina com a extensao esperada. */
    private static String mimeTypeFor(String url) {
        String u = url.toLowerCase();
        int q = u.indexOf('?');
        String path = q >= 0 ? u.substring(0, q) : u;
        if (path.contains(".m3u8")) return MimeTypes.APPLICATION_M3U8;
        if (path.contains(".mpd")) return MimeTypes.APPLICATION_MPD;
        if (path.contains(".ism")) return MimeTypes.APPLICATION_SS;
        return null; // .ts/.mkv/.mp4 etc.: a fabrica padrao resolve pelo extrator
    }

    public void setResizeMode(String aspectRatio) {
        if (playerView == null) return;
        int mode = AspectRatioFrameLayout.RESIZE_MODE_FIT;
        if (aspectRatio != null) {
            if (aspectRatio.equals("FILL_SCREEN") || aspectRatio.equals("FILL")) {
                mode = AspectRatioFrameLayout.RESIZE_MODE_FILL;
            } else if (aspectRatio.equals("ZOOM")) {
                mode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM;
            } else if (aspectRatio.equals("FIXED_WIDTH")) {
                mode = AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH;
            } else if (aspectRatio.equals("FIXED_HEIGHT")) {
                mode = AspectRatioFrameLayout.RESIZE_MODE_FIXED_HEIGHT;
            }
        }
        playerView.setResizeMode(mode);
    }

    /* ------------------------------------------------------------------ */
    /* Controles chamados pelo plugin (via PlayerSession.activity)         */
    /* ------------------------------------------------------------------ */

    public void closeFromJs() {
        emitFinalAndStop();
        finish();
    }

    public void play() { if (player != null) player.play(); }
    public void pause() { if (player != null) player.pause(); }

    public void playPause() {
        if (player == null) return;
        if (player.isPlaying()) player.pause(); else player.play();
    }

    public void stopPlayback() {
        if (player != null) player.stop();
    }

    public void seekTo(long ms) {
        if (player != null) player.seekTo(Math.max(0, ms));
    }

    public void seekBy(long ms) {
        if (player != null) player.seekTo(Math.max(0, player.getCurrentPosition() + ms));
    }

    public void setPlaybackSpeed(float speed) {
        if (player != null && speed > 0) player.setPlaybackSpeed(speed);
    }

    public void showController() { if (playerView != null) playerView.showController(); }
    public void hideController() { if (playerView != null) playerView.hideController(); }

    public void subTitleOff() {
        if (player == null) return;
        TrackSelectionParameters params = player.getTrackSelectionParameters().buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                .build();
        player.setTrackSelectionParameters(params);
    }

    public void selectTrack(int trackType, int index) {
        if (player == null || index < 0) return;
        Tracks tracks = player.getCurrentTracks();
        int seen = -1;
        TrackSelectionParameters.Builder builder = player.getTrackSelectionParameters().buildUpon();
        if (trackType == C.TRACK_TYPE_TEXT) builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false);
        for (Tracks.Group group : tracks.getGroups()) {
            if (group.getType() != trackType) continue;
            for (int i = 0; i < group.length; i++) {
                seen++;
                if (seen == index) {
                    builder.setOverrideForType(new TrackSelectionOverride(
                            group.getMediaTrackGroup(),
                            java.util.Collections.singletonList(i)));
                }
            }
        }
        if (seen >= index) player.setTrackSelectionParameters(builder.build());
    }

    /* ------------------------------------------------------------------ */
    /* Picture-in-Picture                                                  */
    /* ------------------------------------------------------------------ */

    public boolean isPipSupported() {
        try {
            return Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                    && getPackageManager().hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE);
        } catch (Exception e) {
            return false;
        }
    }

    private boolean isPipAllowedByAppOps() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                AppOpsManager ops = (AppOpsManager) getSystemService(Context.APP_OPS_SERVICE);
                if (ops != null) {
                    int mode = ops.checkOpNoThrow(AppOpsManager.OPSTR_PICTURE_IN_PICTURE,
                            android.os.Process.myUid(), getPackageName());
                    return mode == AppOpsManager.MODE_ALLOWED;
                }
            }
        } catch (Exception ignored) {}
        return true; // sem como conferir, tenta e usa o retorno real da chamada
    }

    private Rational pipAspectRatio() {
        int w = PlayerSession.videoWidth, h = PlayerSession.videoHeight;
        if (w > 0 && h > 0) {
            double r = (double) w / (double) h;
            if (r >= 0.41841 && r <= 2.39000) return new Rational(w, h);
        }
        return new Rational(16, 9);
    }

    /** Retorna {success, message} — o MESMO formato que o app ja le. */
    public JSONObject createPIPMode() {
        JSONObject response = new JSONObject();
        try {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
                response.put("success", false);
                response.put("message", "este Android nao tem janelinha (PiP exige Android 8+)");
                return response;
            }
            if (!isPipSupported()) {
                response.put("success", false);
                response.put("message", "este aparelho nao tem o recurso de janelinha (PiP)");
                return response;
            }
            if (!isPipAllowedByAppOps()) {
                response.put("success", false);
                response.put("message", "a janelinha esta desligada para o app: ative em Ajustes > Apps > Will Player TV > Picture-in-picture");
                return response;
            }
            boolean ok = enterPipInternal();
            response.put("success", ok);
            response.put("message", ok ? "PIP mode is active" : "o Android recusou a janelinha agora");
        } catch (Exception e) {
            try {
                response.put("success", false);
                response.put("message", "Failed to createPIPMode: " + e.getMessage());
            } catch (Exception ignored) {}
        }
        return response;
    }

    private boolean enterPipInternal() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false;
        try {
            PictureInPictureParams params = new PictureInPictureParams.Builder()
                    .setAspectRatio(pipAspectRatio())
                    .build();
            return enterPictureInPictureMode(params);
        } catch (Exception e) {
            return false;
        }
    }

    public boolean isInPip() {
        try {
            return Build.VERSION.SDK_INT >= Build.VERSION_CODES.N
                    && isInPictureInPictureMode();
        } catch (Exception e) {
            return false;
        }
    }

    /* ------------------------------------------------------------------ */
    /* Eventos para o JS (mesmo contrato do plugin antigo)                 */
    /* ------------------------------------------------------------------ */

    private void updateSnapshot() {
        if (player == null) return;
        try {
            PlayerSession.positionMs = Math.max(0, player.getCurrentPosition());
            long dur = player.getDuration();
            PlayerSession.durationMs = dur == C.TIME_UNSET ? 0 : Math.max(0, dur);
            PlayerSession.playbackState = player.getPlaybackState();
            PlayerSession.playWhenReady = player.getPlayWhenReady();
            PlayerSession.bufferPercentage = player.getBufferedPercentage();
            VideoSize vs = player.getVideoSize();
            PlayerSession.videoWidth = vs.width;
            PlayerSession.videoHeight = vs.height;
        } catch (Exception ignored) {}
    }

    private JSONObject stateEvent() {
        JSONObject o = PlayerSession.statePayload();
        try { o.put("controllerVisible", playerView != null && playerView.isControllerFullyVisible()); }
        catch (Exception ignored) {}
        return o;
    }

    private JSONObject timelineEvent(Timeline timeline) {
        JSONObject o = new JSONObject();
        try {
            o.put("eventType", "TIMELINE_EVENT");
            if (timeline != null) {
                Timeline.Period period = new Timeline.Period();
                for (int i = 0; i < timeline.getPeriodCount(); i++) {
                    timeline.getPeriod(i, period);
                    o.put("periodDuration" + i, Math.max(0, period.getDurationMs()));
                    o.put("periodWindowPosition" + i, Math.max(0, period.getPositionInWindowMs()));
                }
            }
            o.put("duration", PlayerSession.durationMs);
            o.put("position", PlayerSession.positionMs);
            o.put("playbackState", PlayerSession.playbackStateToString(PlayerSession.playbackState));
            o.put("videoWidth", PlayerSession.videoWidth);
            o.put("videoHeight", PlayerSession.videoHeight);
        } catch (Exception ignored) {}
        return o;
    }

    private JSONObject errorEvent(PlaybackException error) {
        JSONObject o = new JSONObject();
        try {
            o.put("eventType", "PLAYER_ERROR_EVENT");
            String errorType = "UNKNOWN";
            Throwable root = error;
            if (error instanceof ExoPlaybackException) {
                ExoPlaybackException exo = (ExoPlaybackException) error;
                if (exo.type == ExoPlaybackException.TYPE_RENDERER) {
                    errorType = "RENDERER";
                    root = exo.getRendererException();
                } else if (exo.type == ExoPlaybackException.TYPE_SOURCE) {
                    errorType = "SOURCE";
                    root = exo.getSourceException();
                } else if (exo.type == ExoPlaybackException.TYPE_UNEXPECTED) {
                    errorType = "UNEXPECTED";
                    root = exo.getUnexpectedException();
                }
            }
            while (root != null && root.getCause() != null && root.getCause() != root) {
                root = root.getCause();
            }
            o.put("errorType", errorType);
            o.put("errorMessage", root != null && root.getMessage() != null
                    ? root.getMessage()
                    : String.valueOf(error != null ? error.getMessage() : "erro desconhecido"));
        } catch (Exception ignored) {}
        return o;
    }

    private void startTimeUpdates() {
        stopTimeUpdates();
        timeHandler = new Handler(Looper.getMainLooper());
        timeRunnable = new Runnable() {
            @Override
            public void run() {
                if (player != null) {
                    updateSnapshot();
                    JSONObject o = new JSONObject();
                    try { o.put("eventType", "TIMEUPDATE_EVENT"); o.put("position", PlayerSession.positionMs); }
                    catch (Exception ignored) {}
                    PlayerSession.emit(o);
                }
                if (timeHandler != null) timeHandler.postDelayed(this, 1000);
            }
        };
        timeHandler.postDelayed(timeRunnable, 1000);
    }

    private void stopTimeUpdates() {
        if (timeHandler != null && timeRunnable != null) {
            timeHandler.removeCallbacks(timeRunnable);
        }
        timeHandler = null;
        timeRunnable = null;
    }

    /** TIMEUPDATE final (posicao/duracao exatas do fechamento) + STOP_EVENT.
     *  Sai uma unica vez por abertura da tela. */
    private void emitFinalAndStop() {
        if (stopSent) return;
        stopSent = true;
        updateSnapshot();
        try {
            JSONObject t = new JSONObject();
            t.put("eventType", "TIMEUPDATE_EVENT");
            t.put("position", PlayerSession.positionMs);
            PlayerSession.emit(t);

            JSONObject o = new JSONObject();
            o.put("eventType", "STOP_EVENT");
            o.put("position", PlayerSession.positionMs);
            o.put("duration", PlayerSession.durationMs);
            PlayerSession.emit(o);
        } catch (Exception ignored) {}
    }
}
