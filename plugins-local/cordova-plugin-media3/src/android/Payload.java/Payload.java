package ma.naja7host.cordova.plugin.exoplayer;

import org.json.JSONObject;
import org.json.JSONException;
import org.json.JSONArray;

import java.io.File;
import java.io.InputStream;
import java.net.URLConnection;
import java.net.URL;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.regex.Matcher;

import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.util.Log;

import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.util.Util;
import androidx.media3.datasource.DataSource;
import androidx.media3.datasource.DefaultDataSource;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.datasource.cache.CacheDataSource;
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor;
import androidx.media3.datasource.cache.SimpleCache;
import androidx.media3.datasource.okhttp.OkHttpDataSource;
import androidx.media3.exoplayer.dash.DashMediaSource;
import androidx.media3.exoplayer.hls.HlsMediaSource;
import androidx.media3.exoplayer.smoothstreaming.SsMediaSource;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.exoplayer.source.MediaSource;
import androidx.media3.exoplayer.source.ProgressiveMediaSource;
import androidx.media3.extractor.DefaultExtractorsFactory;
import androidx.media3.common.C;

import okhttp3.OkHttpClient;

public class Payload {

    public MediaItem mediaItem;
    public MediaSource mediaSource;
    public Map<String, String> requestHeaders;
    public String uri;
    public String streamTitle;
    public String streamDescription;
    public String streamImage;
    public String streamType;
    public String userAgent;
    public String referer;
    public String origin;
    public String cookie;
    public boolean useCache = false;
    public long cacheSize = 100 * 1024 * 1024;
    public String cacheDir = null;
    public boolean useOkHttp = false;
    public OkHttpClient okHttpClient = null;
    public boolean allowCrossProtocolRedirects = true;
    public int connectTimeoutMs = 8000;
    public int readTimeoutMs = 8000;
    public boolean useCronet = false;
    public String cronetEngine = null;
    public boolean enableDecoderFallback = false;
    public boolean enableAudioTrackSelection = true;
    public boolean enableTextTrackSelection = true;
    public String preferredAudioLanguage = null;
    public String preferredTextLanguage = null;
    public boolean enableTunneling = false;
    public boolean enableOfflinePlayback = false;
    public String drmLicenseUrl = null;
    public String drmScheme = null;
    public Map<String, String> drmRequestHeaders = null;
    public boolean drmMultiSession = false;
    public boolean drmForceDefaultLicenseUrl = false;
    public String drmLicenseRequestHeaders = null;
    public boolean drmPlayClearContentWithoutKey = false;
    public String drmKeyRequestProperties = null;
    public boolean useExoPlayerV2 = false;
    public boolean useExoPlayerV3 = false;
    public boolean useMedia3 = true;
    public String media3Version = "1.8.0";
    public boolean useFFmpeg = true;
    public String ffmpegVersion = "1.8.0+1";
    public boolean useDash = true;
    public boolean useHls = true;
    public boolean useSmoothStreaming = true;
    public boolean useRtsp = false;
    public boolean useRtmp = false;
    public String rtspVersion = null;
    public String rtmpVersion = null;
    public boolean useSubtitles = false;
    public String subtitleUri = null;
    public String subtitleMimeType = null;
    public String subtitleLanguage = null;
    public String subtitleLabel = null;
    public boolean subtitleSelected = false;
    public boolean subtitleAutoSelect = false;
    public boolean subtitleForced = false;
    public int subtitleSelectionFlags = 0;
    public boolean useAudioFocus = true;
    public boolean useWakeLock = true;
    public boolean useWifiLock = true;
    public boolean useForegroundService = false;
    public String foregroundServiceNotificationTitle = null;
    public String foregroundServiceNotificationText = null;
    public String foregroundServiceNotificationIcon = null;
    public boolean usePictureInPicture = false;
    public boolean useAutoEnterPictureInPicture = false;
    public int pictureInPictureAspectRatioWidth = 16;
    public int pictureInPictureAspectRatioHeight = 9;
    public boolean pictureInPictureAutoEnter = false;
    public boolean pictureInPictureSeamlessResize = false;
    public boolean useImmersiveMode = true;
    public boolean useFullscreenPlayer = true;
    public boolean useHideBlackBars = true;
    public boolean useHideTimeout = false;
    public long hideTimeoutDuration = 3000;
    public boolean useStreamTitle = true;
    public boolean useStreamImage = true;
    public boolean useStreamDescription = true;
    public boolean useHideControls = false;
    public boolean useControllerAutoShow = true;
    public boolean useControllerHideOnTouch = true;
    public boolean useBackButton = false;
    public boolean useHideProgress = false;
    public String customUserAgent = null;
    public String customHeaders = null;
    public int customControllerTimeout = 0;
    public boolean customSeekBarIncrements = false;
    public int customSeekBarIncrementMs = 0;

    public Payload() {
        // Default constructor
    }

    public Payload(Context context, JSONObject options, String streamUrl) throws JSONException {
        this.uri = streamUrl;
        this.requestHeaders = new HashMap<String, String>();
        this.drmRequestHeaders = new HashMap<String, String>();
        if (null != options) {
            this.streamTitle = options.optString("streamTitle", null);
            this.streamDescription = options.optString("streamDescription", null);
            this.streamImage = options.optString("streamImage", null);
            this.streamType = options.optString("streamType", null);
            this.userAgent = options.optString("userAgent", null);
            this.referer = options.optString("referer", null);
            this.origin = options.optString("origin", null);
            this.cookie = options.optString("cookie", null);
            this.useCache = options.optBoolean("useCache", this.useCache);
            this.cacheSize = options.optLong("cacheSize", this.cacheSize);
            this.cacheDir = options.optString("cacheDir", this.cacheDir);
            this.useOkHttp = options.optBoolean("useOkHttp", this.useOkHttp);
            this.allowCrossProtocolRedirects = options.optBoolean("allowCrossProtocolRedirects", this.allowCrossProtocolRedirects);
            this.connectTimeoutMs = options.optInt("connectTimeoutMs", this.connectTimeoutMs);
            this.readTimeoutMs = options.optInt("readTimeoutMs", this.readTimeoutMs);
            this.useCronet = options.optBoolean("useCronet", this.useCronet);
            this.cronetEngine = options.optString("cronetEngine", this.cronetEngine);
            this.enableDecoderFallback = options.optBoolean("enableDecoderFallback", this.enableDecoderFallback);
            this.enableAudioTrackSelection = options.optBoolean("enableAudioTrackSelection", this.enableAudioTrackSelection);
            this.enableTextTrackSelection = options.optBoolean("enableTextTrackSelection", this.enableTextTrackSelection);
            this.preferredAudioLanguage = options.optString("preferredAudioLanguage", this.preferredAudioLanguage);
            this.preferredTextLanguage = options.optString("preferredTextLanguage", this.preferredTextLanguage);
            this.enableTunneling = options.optBoolean("enableTunneling", this.enableTunneling);
            this.enableOfflinePlayback = options.optBoolean("enableOfflinePlayback", this.enableOfflinePlayback);
            this.drmLicenseUrl = options.optString("drmLicenseUrl", this.drmLicenseUrl);
            this.drmScheme = options.optString("drmScheme", this.drmScheme);
            this.drmMultiSession = options.optBoolean("drmMultiSession", this.drmMultiSession);
            this.drmForceDefaultLicenseUrl = options.optBoolean("drmForceDefaultLicenseUrl", this.drmForceDefaultLicenseUrl);
            this.drmLicenseRequestHeaders = options.optString("drmLicenseRequestHeaders", this.drmLicenseRequestHeaders);
            this.drmPlayClearContentWithoutKey = options.optBoolean("drmPlayClearContentWithoutKey", this.drmPlayClearContentWithoutKey);
            this.drmKeyRequestProperties = options.optString("drmKeyRequestProperties", this.drmKeyRequestProperties);
            this.useExoPlayerV2 = options.optBoolean("useExoPlayerV2", this.useExoPlayerV2);
            this.useExoPlayerV3 = options.optBoolean("useExoPlayerV3", this.useExoPlayerV3);
            this.useMedia3 = options.optBoolean("useMedia3", this.useMedia3);
            this.media3Version = options.optString("media3Version", this.media3Version);
            this.useFFmpeg = options.optBoolean("useFFmpeg", this.useFFmpeg);
            this.ffmpegVersion = options.optString("ffmpegVersion", this.ffmpegVersion);
            this.useDash = options.optBoolean("useDash", this.useDash);
            this.useHls = options.optBoolean("useHls", this.useHls);
            this.useSmoothStreaming = options.optBoolean("useSmoothStreaming", this.useSmoothStreaming);
            this.useRtsp = options.optBoolean("useRtsp", this.useRtsp);
            this.useRtmp = options.optBoolean("useRtmp", this.useRtmp);
            this.rtspVersion = options.optString("rtspVersion", this.rtspVersion);
            this.rtmpVersion = options.optString("rtmpVersion", this.rtmpVersion);
            this.useSubtitles = options.optBoolean("useSubtitles", this.useSubtitles);
            this.subtitleUri = options.optString("subtitleUri", this.subtitleUri);
            this.subtitleMimeType = options.optString("subtitleMimeType", this.subtitleMimeType);
            this.subtitleLanguage = options.optString("subtitleLanguage", this.subtitleLanguage);
            this.subtitleLabel = options.optString("subtitleLabel", this.subtitleLabel);
            this.subtitleSelected = options.optBoolean("subtitleSelected", this.subtitleSelected);
            this.subtitleAutoSelect = options.optBoolean("subtitleAutoSelect", this.subtitleAutoSelect);
            this.subtitleForced = options.optBoolean("subtitleForced", this.subtitleForced);
            this.subtitleSelectionFlags = options.optInt("subtitleSelectionFlags", this.subtitleSelectionFlags);
            this.useAudioFocus = options.optBoolean("useAudioFocus", this.useAudioFocus);
            this.useWakeLock = options.optBoolean("useWakeLock", this.useWakeLock);
            this.useWifiLock = options.optBoolean("useWifiLock", this.useWifiLock);
            this.useForegroundService = options.optBoolean("useForegroundService", this.useForegroundService);
            this.foregroundServiceNotificationTitle = options.optString("foregroundServiceNotificationTitle", this.foregroundServiceNotificationTitle);
            this.foregroundServiceNotificationText = options.optString("foregroundServiceNotificationText", this.foregroundServiceNotificationText);
            this.foregroundServiceNotificationIcon = options.optString("foregroundServiceNotificationIcon", this.foregroundServiceNotificationIcon);
            this.usePictureInPicture = options.optBoolean("usePictureInPicture", this.usePictureInPicture);
            this.useAutoEnterPictureInPicture = options.optBoolean("useAutoEnterPictureInPicture", this.useAutoEnterPictureInPicture);
            this.pictureInPictureAspectRatioWidth = options.optInt("pictureInPictureAspectRatioWidth", this.pictureInPictureAspectRatioWidth);
            this.pictureInPictureAspectRatioHeight = options.optInt("pictureInPictureAspectRatioHeight", this.pictureInPictureAspectRatioHeight);
            this.pictureInPictureAutoEnter = options.optBoolean("pictureInPictureAutoEnter", this.pictureInPictureAutoEnter);
            this.pictureInPictureSeamlessResize = options.optBoolean("pictureInPictureSeamlessResize", this.pictureInPictureSeamlessResize);
            this.useImmersiveMode = options.optBoolean("useImmersiveMode", this.useImmersiveMode);
            this.useFullscreenPlayer = options.optBoolean("useFullscreenPlayer", this.useFullscreenPlayer);
            this.useHideBlackBars = options.optBoolean("useHideBlackBars", this.useHideBlackBars);
            this.useHideTimeout = options.optBoolean("useHideTimeout", this.useHideTimeout);
            this.hideTimeoutDuration = options.optLong("hideTimeoutDuration", this.hideTimeoutDuration);
            this.useStreamTitle = options.optBoolean("useStreamTitle", this.useStreamTitle);
            this.useStreamImage = options.optBoolean("useStreamImage", this.useStreamImage);
            this.useStreamDescription = options.optBoolean("useStreamDescription", this.useStreamDescription);
            this.useHideControls = options.optBoolean("useHideControls", this.useHideControls);
            this.useControllerAutoShow = options.optBoolean("useControllerAutoShow", this.useControllerAutoShow);
            this.useControllerHideOnTouch = options.optBoolean("useControllerHideOnTouch", this.useControllerHideOnTouch);
            this.useBackButton = options.optBoolean("useBackButton", this.useBackButton);
            this.useHideProgress = options.optBoolean("useHideProgress", this.useHideProgress);
            this.customUserAgent = options.optString("customUserAgent", this.customUserAgent);
            this.customHeaders = options.optString("customHeaders", this.customHeaders);
            this.customControllerTimeout = options.optInt("customControllerTimeout", this.customControllerTimeout);
            this.customSeekBarIncrements = options.optBoolean("customSeekBarIncrements", this.customSeekBarIncrements);
            this.customSeekBarIncrementMs = options.optInt("customSeekBarIncrementMs", this.customSeekBarIncrementMs);
        }
        this.mediaItem = buildMediaItem(context, streamUrl);
        this.mediaSource = buildMediaSource(context, this.mediaItem);
    }

    private MediaItem buildMediaItem(Context context, String streamUrl) {
        MediaMetadata.Builder metadataBuilder = new MediaMetadata.Builder();
        if (null != this.streamTitle) {
            metadataBuilder.setTitle(this.streamTitle);
        }
        if (null != this.streamDescription) {
            metadataBuilder.setDescription(this.streamDescription);
        }
        if (null != this.streamImage) {
            metadataBuilder.setArtworkUri(Uri.parse(this.streamImage));
        }
        MediaItem.Builder builder = new MediaItem.Builder()
            .setUri(streamUrl)
            .setMediaMetadata(metadataBuilder.build());
        if (null != this.streamType) {
            builder.setMimeType(this.streamType);
        }
        return builder.build();
    }

    private MediaSource buildMediaSource(Context context, MediaItem mediaItem) {
        DataSource.Factory dataSourceFactory = buildDataSourceFactory(context);
        String mimeType = mediaItem.localConfiguration != null ? mediaItem.localConfiguration.mimeType : null;
        if (null == mimeType) {
            mimeType = inferMimeType(this.uri);
        }
        if (MimeTypes.APPLICATION_MPD.equals(mimeType)) {
            return new DashMediaSource.Factory(dataSourceFactory).createMediaSource(mediaItem);
        } else if (MimeTypes.APPLICATION_M3U8.equals(mimeType)) {
            return new HlsMediaSource.Factory(dataSourceFactory).createMediaSource(mediaItem);
        } else if (MimeTypes.APPLICATION_SS.equals(mimeType)) {
            return new SsMediaSource.Factory(dataSourceFactory).createMediaSource(mediaItem);
        } else {
            return new ProgressiveMediaSource.Factory(dataSourceFactory).createMediaSource(mediaItem);
        }
    }

    private DataSource.Factory buildDataSourceFactory(Context context) {
        DefaultHttpDataSource.Factory httpFactory = new DefaultHttpDataSource.Factory()
            .setUserAgent(this.userAgent != null ? this.userAgent : Util.getUserAgent(context, "ExoPlayer"))
            .setConnectTimeoutMs(this.connectTimeoutMs)
            .setReadTimeoutMs(this.readTimeoutMs)
            .setAllowCrossProtocolRedirects(this.allowCrossProtocolRedirects);
        if (null != this.requestHeaders) {
            for (Map.Entry<String, String> entry : this.requestHeaders.entrySet()) {
                httpFactory.setDefaultRequestProperty(entry.getKey(), entry.getValue());
            }
        }
        if (this.useCache) {
            File cacheDir = this.cacheDir != null ? new File(this.cacheDir) : new File(context.getCacheDir(), "exoplayer");
            SimpleCache cache = new SimpleCache(cacheDir, new LeastRecentlyUsedCacheEvictor(this.cacheSize));
            return new CacheDataSource.Factory()
                .setCache(cache)
                .setUpstreamDataSourceFactory(httpFactory);
        }
        return new DefaultDataSource.Factory(context, httpFactory);
    }

    private String inferMimeType(String uri) {
        if (null == uri) {
            return null;
        }
        String lower = uri.toLowerCase();
        if (lower.contains(".mpd")) {
            return MimeTypes.APPLICATION_MPD;
        } else if (lower.contains(".m3u8")) {
            return MimeTypes.APPLICATION_M3U8;
        } else if (lower.contains(".ism")) {
            return MimeTypes.APPLICATION_SS;
        } else if (lower.contains(".mp4")) {
            return MimeTypes.VIDEO_MP4;
        } else if (lower.contains(".mp3")) {
            return MimeTypes.AUDIO_MPEG;
        } else if (lower.contains(".webm")) {
            return MimeTypes.VIDEO_WEBM;
        } else if (lower.contains(".mkv")) {
            return MimeTypes.VIDEO_MATROSKA;
        }
        return null;
    }
}
