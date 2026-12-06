package com.willplayer.nativeplayer;

import androidx.media3.common.Player;
import androidx.media3.ui.PlayerView;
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

    /* v31: a view que está exibindo o player compartilhado agora (a
       PlayerView da PlayerActivity OU a embutida na MainActivity) — o
       NativePlayerCore a usa para reafirmar o FIT quando o tamanho do
       vídeo chega. Quem anexa registra; quem desanexa limpa. */
    public static volatile PlayerView attachedView;

    /* v38: a view EMBUTIDA (player pequeno) em si, quando é ela a
       anexada — o NativePlayerCore a distingue da view da tela cheia
       para aplicar nela o encaixe próprio (fitInlineView: letterbox
       no LayoutParams, com a rotação do stream) em vez de reafirmar
       o FIT do Media3. Quem anexa registra; quem desanexa limpa. */
    public static volatile PlayerView inlineView;

    /* v40: a política de encaixe da view embutida é COBRIR a caixa
       (fill/crop), não o letterbox FIT da v38 — pedido do usuário:
       TODO player pequeno (a prévia do Ao Vivo e o mini do detalhe,
       filmes e episódios) cobre a moldura 16:9 inteira, cortando o
       excesso, como nos outros players. Quem manda é o JS, na flag
       'fit' das chamadas embutidas (showInline / setInlineRect /
       attachInline); o plugin grava aqui e o NativePlayerCore.
       fitInlineView escolhe a conta por esta flag. Sem a flag (ou
       com 'fit'), vale o FIT clássico da v38. A tela cheia NÃO lê
       esta flag: segue no FIT de sempre. */
    public static volatile boolean inlineFitFill = false;

    /* v31: a sessão está ancorada no player pequeno — o Voltar da tela
       cheia devolve a sessão para a view embutida em vez de encerrar. */
    public static volatile boolean returnToInline = false;

    /* v31: a PlayerActivity está fechando SÓ para devolver a sessão à
       view embutida (sem STOP_EVENT e sem liberar o player). Quem liga
       é o onBackPressed ancorado; quem consome é o onDestroy. */
    public static volatile boolean detachToInline = false;

    /* v31: gancho que o plugin registra para anexar a view embutida na
       MainActivity quando a PlayerActivity fecha em modo detach. Roda
       na thread em que o onDestroy da PlayerActivity rodar (a UI). */
    public static volatile Runnable inlineAttacher;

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
        } catch (Throwable ignored) {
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
