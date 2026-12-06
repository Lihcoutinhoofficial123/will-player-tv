package com.willplayer.nativeplayer;

import androidx.media3.common.Player;
import org.apache.cordova.CallbackContext;
import org.apache.cordova.PluginResult;
import org.json.JSONObject;

/**
 * Ponte estatica entre o WillNativePlugin (que roda na MainActivity do
 * Cordova) e a PlayerActivity (a tela do video). As duas activities vivem
 * no mesmo processo, entao o estado compartilhado fica aqui:
 *
 *  - eventCallback: o callback persistente do show() — e por ele que os
 *    eventos (TIMEUPDATE / STATE_CHANGED / PLAYER_ERROR / STOP) chegam
 *    ao JS, no mesmo formato que o app ja consumia do plugin antigo.
 *  - activity: a PlayerActivity aberta (ou null).
 *  - o retrato (snapshot) do player: posicao/duracao/estado/tamanho do
 *    video, atualizado pela PlayerActivity a cada evento e a cada
 *    TIMEUPDATE — e o que getState/getDuration/getCurrentPosition leem.
 */
public class PlayerSession {

    public static volatile CallbackContext eventCallback;
    public static volatile PlayerActivity activity;

    public static volatile long positionMs = 0;
    public static volatile long durationMs = 0;
    public static volatile int playbackState = Player.STATE_IDLE;
    public static volatile boolean playWhenReady = false;
    public static volatile int bufferPercentage = 0;
    public static volatile int videoWidth = 0;
    public static volatile int videoHeight = 0;

    public static void resetSnapshot() {
        positionMs = 0;
        durationMs = 0;
        playbackState = Player.STATE_IDLE;
        playWhenReady = false;
        bufferPercentage = 0;
        videoWidth = 0;
        videoHeight = 0;
    }

    /** Envia um evento ao callback do show(), mantendo o canal aberto. */
    public static void emit(JSONObject payload) {
        CallbackContext cb = eventCallback;
        if (cb == null || payload == null) return;
        try {
            PluginResult result = new PluginResult(PluginResult.Status.OK, payload);
            result.setKeepCallback(true);
            cb.sendPluginResult(result);
        } catch (Exception ignored) {
            // O JS pode ter recarregado a WebView; o proximo show() registra
            // um callback novo. Nada a fazer aqui.
        }
    }

    public static String playbackStateToString(int state) {
        switch (state) {
            case Player.STATE_BUFFERING: return "STATE_BUFFERING";
            case Player.STATE_READY: return "STATE_READY";
            case Player.STATE_ENDED: return "STATE_ENDED";
            case Player.STATE_IDLE:
            default: return "STATE_IDLE";
        }
    }

    /** O mesmo formato de estado que o plugin antigo devolvia no getState. */
    public static JSONObject statePayload() {
        JSONObject o = new JSONObject();
        try {
            o.put("eventType", "STATE_CHANGED_EVENT");
            o.put("duration", durationMs);
            o.put("position", positionMs);
            o.put("playWhenReady", playWhenReady);
            o.put("playbackState", playbackStateToString(playbackState));
            o.put("bufferPercentage", bufferPercentage);
            o.put("videoWidth", videoWidth);
            o.put("videoHeight", videoHeight);
            o.put("controllerVisible", false);
        } catch (Exception ignored) {}
        return o;
    }
}
