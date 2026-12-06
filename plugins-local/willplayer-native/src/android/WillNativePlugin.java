package com.willplayer.nativeplayer;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.PlayerView;

import org.apache.cordova.CallbackContext;
import org.apache.cordova.CordovaInterface;
import org.apache.cordova.CordovaPlugin;
import org.apache.cordova.CordovaWebView;
import org.apache.cordova.PluginResult;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Plugin Cordova do player nativo do Will Player TV (willplayer-native).
 *
 * Roda na MainActivity e conversa com a PlayerActivity (a tela do video)
 * pela PlayerSession estatica. O servico continua chamando "ExoPlayer" e
 * as acoes/eventos sao os mesmos do plugin antigo — o JS do app nao muda.
 *
 *  show           -> abre a PlayerActivity (ou troca o video dela) e
 *                    registra o callback persistente de eventos;
 *  close          -> finish() na PlayerActivity (o STOP_EVENT sai dela);
 *  getState etc.  -> leem o retrato (snapshot) mantido pela Activity;
 *  createPIPMode  -> enterPictureInPictureMode NA PlayerActivity, com o
 *                    retorno real do Android;
 *  openExternal   -> ACTION_VIEW video/* no Java (nunca pela WebView).
 */
public class WillNativePlugin extends CordovaPlugin {

    /* v31: a view EMBUTIDA (player pequeno) — um FrameLayout com a
       PlayerView do player compartilhado (NativePlayerCore), filho da
       view-raiz da MainActivity, posicionado no retângulo (dp) que o
       JS manda. Estático porque a instância do plugin pode ser
       recriada pelo Cordova; a view pertence à Activity. */
    private static FrameLayout inlineContainer;
    private static PlayerView inlineView;
    private static boolean inlineAttached = false;

    /* v32 (item 3): o OverrideUserAgent do config.xml NAO pegou — o
       log da v31 gravou o User-Agent padrao da WebView
       ("Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36
       Chrome/126... Mobile Safari"), nao o UA de player que o
       ExoPlayer usa nas requisicoes. Aqui o plugin aplica o MESMO UA
       (NativePlayerCore.STREAM_USER_AGENT) direto nas configuracoes da
       WebView do Cordova, na subida do plugin (onload=true no
       plugin.xml). A prova e a linha de diagnostico que o app grava na
       abertura ("User-Agent da WebView: " + navigator.userAgent): se
       ela continuar mostrando o UA padrao, o navigator.userAgent nao
       reflete o ajuste neste aparelho e o relato da entrega diz isso
       com honestidade (a correcao de velocidade e o item 2, nao este). */
    @Override
    public void initialize(CordovaInterface cordova, CordovaWebView webView) {
        super.initialize(cordova, webView);
        applyWebViewUserAgent(webView);
    }

    private void applyWebViewUserAgent(CordovaWebView webView) {
        try {
            if (webView == null) return;
            final View view = webView.getView();
            if (!(view instanceof android.webkit.WebView)) return;
            final android.webkit.WebView wv = (android.webkit.WebView) view;
            Runnable r = new Runnable() {
                @Override public void run() {
                    try { wv.getSettings().setUserAgentString(NativePlayerCore.STREAM_USER_AGENT); }
                    catch (Throwable ignored) {}
                }
            };
            Activity act = cordova != null ? cordova.getActivity() : null;
            if (act != null) act.runOnUiThread(r); else r.run();
        } catch (Throwable ignored) {}
    }

    @Override
    public boolean execute(String action, JSONArray data, CallbackContext callbackContext) {
        try {
            if (action.equals("show")) {
                return handleShow(data, callbackContext);
            } else if (action.equals("showInline")) {
                return handleShowInline(data, callbackContext);
            } else if (action.equals("setInlineRect")) {
                return handleSetInlineRect(data, callbackContext);
            } else if (action.equals("hideInline")) {
                return handleHideInline(callbackContext);
            } else if (action.equals("toFullscreen")) {
                return handleToFullscreen(callbackContext);
            } else if (action.equals("close")) {
                return handleClose(callbackContext);
            } else if (action.equals("getState")) {
                callbackContext.success(PlayerSession.statePayload());
                return true;
            } else if (action.equals("getDuration")) {
                JSONObject o = new JSONObject();
                o.put("duration", PlayerSession.durationMs);
                callbackContext.success(o);
                return true;
            } else if (action.equals("getCurrentPosition")) {
                JSONObject o = new JSONObject();
                o.put("position", PlayerSession.positionMs);
                callbackContext.success(o);
                return true;
            } else if (action.equals("play")) {
                runTransport(new ActivityAction() {
                    @Override public void run(PlayerActivity a) { a.play(); }
                }, new Runnable() {
                    @Override public void run() { NativePlayerCore.play(); }
                });
                callbackContext.success();
                return true;
            } else if (action.equals("pause")) {
                runTransport(new ActivityAction() {
                    @Override public void run(PlayerActivity a) { a.pause(); }
                }, new Runnable() {
                    @Override public void run() { NativePlayerCore.pause(); }
                });
                callbackContext.success();
                return true;
            } else if (action.equals("playPause")) {
                runTransport(new ActivityAction() {
                    @Override public void run(PlayerActivity a) { a.playPause(); }
                }, new Runnable() {
                    @Override public void run() { NativePlayerCore.playPause(); }
                });
                callbackContext.success();
                return true;
            } else if (action.equals("stop")) {
                runTransport(new ActivityAction() {
                    @Override public void run(PlayerActivity a) { a.stopPlayback(); }
                }, new Runnable() {
                    @Override public void run() { NativePlayerCore.stopPlayback(); }
                });
                callbackContext.success();
                return true;
            } else if (action.equals("seekTo")) {
                final long ms = data.optLong(0, 0);
                runTransport(new ActivityAction() {
                    @Override public void run(PlayerActivity a) { a.seekTo(ms); }
                }, new Runnable() {
                    @Override public void run() { NativePlayerCore.seekTo(ms); }
                });
                callbackContext.success();
                return true;
            } else if (action.equals("seekBy")) {
                final long ms = data.optLong(0, 0);
                runTransport(new ActivityAction() {
                    @Override public void run(PlayerActivity a) { a.seekBy(ms); }
                }, new Runnable() {
                    @Override public void run() { NativePlayerCore.seekBy(ms); }
                });
                callbackContext.success();
                return true;
            } else if (action.equals("setPlaybackSpeed")) {
                final float speed = (float) data.optDouble(0, 1.0);
                runTransport(new ActivityAction() {
                    @Override public void run(PlayerActivity a) { a.setPlaybackSpeed(speed); }
                }, new Runnable() {
                    @Override public void run() { NativePlayerCore.setPlaybackSpeed(speed); }
                });
                callbackContext.success();
                return true;
            } else if (action.equals("setStream")) {
                // Troca o video: se a tela esta aberta, recarrega nela;
                // se nao esta, abre a tela com a URL (mesma rota do show).
                final String url = data.optString(0, null);
                JSONObject params = new JSONObject();
                params.put("url", url);
                JSONObject controller = data.optJSONObject(1);
                if (controller != null) params.put("controller", controller);
                return handleShow(new JSONArray().put(params), callbackContext);
            } else if (action.equals("showController")) {
                runOnPlayerActivity(new ActivityAction() {
                    @Override public void run(PlayerActivity a) { a.showController(); }
                });
                callbackContext.success();
                return true;
            } else if (action.equals("hideController")) {
                runOnPlayerActivity(new ActivityAction() {
                    @Override public void run(PlayerActivity a) { a.hideController(); }
                });
                callbackContext.success();
                return true;
            } else if (action.equals("setController") || action.equals("setZIndex")
                    || action.equals("setSubtitleStyle")) {
                // Sem efeito neste desenho (controlador = o padrao do
                // PlayerView; a tela e uma Activity por cima de tudo).
                callbackContext.success();
                return true;
            } else if (action.equals("setAspectRatio")) {
                final String aspect = data.optString(0, null);
                runOnPlayerActivity(new ActivityAction() {
                    @Override public void run(PlayerActivity a) { a.setResizeMode(aspect); }
                });
                callbackContext.success();
                return true;
            } else if (action.equals("subTitleOff")) {
                runOnPlayerActivity(new ActivityAction() {
                    @Override public void run(PlayerActivity a) { a.subTitleOff(); }
                });
                callbackContext.success();
                return true;
            } else if (action.equals("setAudioTrack")) {
                final int index = data.optInt(0, -1);
                runOnPlayerActivity(new ActivityAction() {
                    @Override public void run(PlayerActivity a) {
                        a.selectTrack(androidx.media3.common.C.TRACK_TYPE_AUDIO, index);
                    }
                });
                callbackContext.success();
                return true;
            } else if (action.equals("setSubtitleTrack")) {
                final int index = data.optInt(0, -1);
                runOnPlayerActivity(new ActivityAction() {
                    @Override public void run(PlayerActivity a) {
                        a.selectTrack(androidx.media3.common.C.TRACK_TYPE_TEXT, index);
                    }
                });
                callbackContext.success();
                return true;
            } else if (action.equals("isPipModeSupported")) {
                JSONObject response = new JSONObject();
                PlayerActivity a = PlayerSession.activity;
                boolean supported = a != null ? a.isPipSupported() : isPipSupportedHere();
                response.put("success", supported);
                response.put("message", supported ? "PIP mode is supported" : "PIP mode is not supported");
                callbackContext.success(response);
                return true;
            } else if (action.equals("createPIPMode")) {
                return handleCreatePip(callbackContext);
            } else if (action.equals("isPipMode")) {
                JSONObject response = new JSONObject();
                PlayerActivity a = PlayerSession.activity;
                boolean inPip = a != null && a.isInPip();
                response.put("success", inPip);
                response.put("message", inPip ? "PIP mode is active" : "PIP mode is not active");
                callbackContext.success(response);
                return true;
            } else if (action.equals("openExternal")) {
                return handleOpenExternal(data, callbackContext);
            }
            callbackContext.error("Acao desconhecida: " + action);
            return false;
        } catch (Throwable t) {
            /* v28: nem um Error escapa do execute() — a resposta de erro
               pelo callback e o que mantem o app vivo e informado. */
            try { callbackContext.error(String.valueOf(t.getMessage())); } catch (Throwable ignored) {}
            return false;
        }
    }

    /* ------------------------------------------------------------------ */

    private interface ActivityAction {
        void run(PlayerActivity activity);
    }

    /** Roda a acao na UI thread DA PlayerActivity (se ela estiver aberta). */
    private void runOnPlayerActivity(final ActivityAction action) {
        final PlayerActivity a = PlayerSession.activity;
        if (a == null) return;
        a.runOnUiThread(new Runnable() {
            @Override public void run() {
                try { action.run(a); } catch (Throwable ignored) {}
            }
        });
    }

    /* v31: os controles de TRANSPORTE (play/pause/seek...) valem para a
       SESSAO, esteja ela na tela cheia ou no player pequeno: sem a
       PlayerActivity aberta, eles vao direto ao player compartilhado
       (na UI thread da MainActivity). */
    private void runTransport(final ActivityAction action, final Runnable coreAction) {
        final PlayerActivity a = PlayerSession.activity;
        if (a != null) {
            a.runOnUiThread(new Runnable() {
                @Override public void run() {
                    try { action.run(a); } catch (Throwable ignored) {}
                }
            });
        } else if (coreAction != null) {
            cordova.getActivity().runOnUiThread(new Runnable() {
                @Override public void run() {
                    try { coreAction.run(); } catch (Throwable ignored) {}
                }
            });
        }
    }

    private boolean handleShow(JSONArray data, final CallbackContext callbackContext) throws JSONException {
        JSONObject params = data.optJSONObject(0);
        if (params == null) {
            callbackContext.error("show: parametros ausentes");
            return true;
        }
        final String url = params.optString("url", null);
        if (url == null || url.length() == 0) {
            callbackContext.error("show: url ausente");
            return true;
        }
        JSONObject controller = params.optJSONObject("controller");
        final Intent intent = new Intent(cordova.getActivity(), PlayerActivity.class);
        intent.putExtra(PlayerActivity.EXTRA_URL, url);
        intent.putExtra(PlayerActivity.EXTRA_USER_AGENT, params.optString("userAgent", "WillPlayerTV"));
        intent.putExtra(PlayerActivity.EXTRA_SEEK_TO, params.optLong("seekTo", 0));
        intent.putExtra(PlayerActivity.EXTRA_AUTO_PLAY, params.optBoolean("autoPlay", true));
        intent.putExtra(PlayerActivity.EXTRA_ASPECT, params.optString("aspectRatio", ""));
        if (controller != null) {
            intent.putExtra(PlayerActivity.EXTRA_TITLE, controller.optString("streamTitle", ""));
        }
        // O callback DESTE show e o canal de eventos do video (persistente).
        PlayerSession.eventCallback = callbackContext;
        /* v32 (item 1): o show() pode nascer ANCORADO — o JS manda
           returnToInline=true quando a abertura tem caixa de mini para
           receber a sessao no Voltar (ao vivo na tela de canais; filme/
           episodio no detalhe). A v31 ZERAVA a ancora aqui sempre:
           a sessao que nascia na tela cheia nunca voltava para o
           player pequeno — no Voltar a tela fechava de verdade e o
           caminho de volta caia numa carga nova (o erro + "tentar de
           novo" que o usuario via em alguns filmes na telinha). Com a
           ancora, registra o anexador da view embutida igual ao
           showInline: o Voltar da PlayerActivity vira detach puro
           (re-parentizacao da view sobre a sessao viva, sem carga). */
        PlayerSession.returnToInline = params.optBoolean("returnToInline", false);
        PlayerSession.detachToInline = false;
        if (PlayerSession.returnToInline) registerInlineAttacher();
        PlayerSession.resetSnapshot();
        cordova.getActivity().runOnUiThread(new Runnable() {
            @Override public void run() {
                try {
                    /* A view embutida sai de cena: a sessao segue na
                       tela cheia (a PlayerActivity anexa a sua view). */
                    detachInlineView();
                    cordova.getActivity().startActivity(intent);
                } catch (Throwable t) {
                    try { callbackContext.error(String.valueOf(t.getMessage())); } catch (Throwable ignored) {}
                }
            }
        });
        // Mantem o canal aberto: quem responde de verdade sao os eventos
        // emitidos pela PlayerActivity via PlayerSession.emit().
        PluginResult keepOpen = new PluginResult(PluginResult.Status.NO_RESULT);
        keepOpen.setKeepCallback(true);
        callbackContext.sendPluginResult(keepOpen);
        return true;
    }

    /* ------------------------------------------------------------------ */
    /* v31: PLAYER EMBUTIDO (player pequeno)                               */
    /* ------------------------------------------------------------------ */

    /* Fecha a sessao de verdade, esteja ela na tela cheia ou so no
       player pequeno. Sem Activity, o TIMEUPDATE final + STOP_EVENT
       saem daqui (na tela cheia quem emite e a PlayerActivity) e o
       player compartilhado e liberado. */
    private boolean handleClose(final CallbackContext callbackContext) {
        PlayerSession.returnToInline = false;
        PlayerSession.detachToInline = false;
        final PlayerActivity a = PlayerSession.activity;
        cordova.getActivity().runOnUiThread(new Runnable() {
            @Override public void run() {
                detachInlineView();
                if (a != null) {
                    try { a.closeFromJs(); } catch (Throwable ignored) {}
                } else if (NativePlayerCore.hasPlayer()) {
                    try {
                        NativePlayerCore.updateSnapshot();
                        JSONObject t = new JSONObject();
                        t.put("eventType", "TIMEUPDATE_EVENT");
                        t.put("position", PlayerSession.positionMs);
                        PlayerSession.emit(t);
                        JSONObject o = new JSONObject();
                        o.put("eventType", "STOP_EVENT");
                        o.put("position", PlayerSession.positionMs);
                        o.put("duration", PlayerSession.durationMs);
                        PlayerSession.emit(o);
                    } catch (Throwable ignored) {}
                    NativePlayerCore.release();
                }
            }
        });
        callbackContext.success();
        return true;
    }

    /* Abre o stream na view embutida (ou reanexa a MESMA sessao que ja
       esta no player compartilhado — sem conexao nova). O canal de
       eventos e o mesmo do show(). */
    private boolean handleShowInline(JSONArray data, final CallbackContext callbackContext) throws JSONException {
        JSONObject params = data.optJSONObject(0);
        if (params == null) {
            callbackContext.error("showInline: parametros ausentes");
            return true;
        }
        final String url = params.optString("url", null);
        if (url == null || url.length() == 0) {
            callbackContext.error("showInline: url ausente");
            return true;
        }
        final long seekTo = params.optLong("seekTo", 0);
        final boolean autoPlay = params.optBoolean("autoPlay", true);
        final boolean forceReload = params.optBoolean("forceReload", false);
        final JSONObject rect = params.optJSONObject("rect");
        PlayerSession.returnToInline = params.optBoolean("returnToInline", false);
        PlayerSession.eventCallback = callbackContext;
        registerInlineAttacher();
        final Activity act = cordova.getActivity();
        act.runOnUiThread(new Runnable() {
            @Override public void run() {
                try {
                    /* "Mesma sessao" so vale com o player VIVO naquele
                       stream: depois de um stop() (o repreparo de
                       SOURCE para o player antes de repreparar), o
                       estado volta a IDLE e a carga TEM que acontecer
                       de novo — senao o repreparo nao recarregaria
                       nada e o player pequeno ficaria mudo. */
                    boolean sameSession = false;
                    if (NativePlayerCore.hasPlayer() && url.equals(NativePlayerCore.currentUrl)) {
                        try {
                            int ps = NativePlayerCore.player.getPlaybackState();
                            /* v32 (item 1): sessao VIVA = READY ou
                               BUFFERING. A conta antiga (tudo que nao
                               fosse IDLE) tratava o STATE_ENDED como
                               sessao viva: o attach pulava a carga e o
                               player pequeno ficava MORTO — era um dos
                               furos do erro/retry na telinha. ENDED e
                               IDLE recarregam; o attach em si continua
                               re-parentizacao pura da view. */
                            sameSession = ps == androidx.media3.common.Player.STATE_READY
                                    || ps == androidx.media3.common.Player.STATE_BUFFERING;
                        } catch (Throwable ignored) { sameSession = false; }
                    }
                    boolean needLoad = !sameSession || forceReload;
                    if (needLoad) PlayerSession.resetSnapshot();
                    attachInlineView(act);
                    if (rect != null) applyInlineRect(rect);
                    if (needLoad) {
                        NativePlayerCore.load(act, url, seekTo, autoPlay);
                    } else if (seekTo > 0) {
                        NativePlayerCore.seekTo(seekTo);
                    }
                    NativePlayerCore.startTimeUpdates();
                } catch (Throwable t) {
                    NativePlayerCore.emitErrorEvent("UNEXPECTED",
                            "o player pequeno nao conseguiu abrir: " + NativePlayerCore.rootMessage(t));
                }
            }
        });
        PluginResult keepOpen = new PluginResult(PluginResult.Status.NO_RESULT);
        keepOpen.setKeepCallback(true);
        callbackContext.sendPluginResult(keepOpen);
        return true;
    }

    /* O gancho que a PlayerActivity chama ao fechar em modo detach:
       reanexa a view embutida para a sessao continuar no pequeno. */
    private void registerInlineAttacher() {
        PlayerSession.inlineAttacher = new Runnable() {
            @Override public void run() {
                try { attachInlineView(cordova.getActivity()); } catch (Throwable ignored) {}
            }
        };
    }

    /* Anexa (criando se preciso) a view embutida na raiz da
       MainActivity e liga a PlayerView ao player compartilhado. */
    private void attachInlineView(Activity act) {
        ViewGroup root = (ViewGroup) act.findViewById(android.R.id.content);
        if (root == null) return;
        if (inlineContainer == null || inlineContainer.getParent() != root) {
            if (inlineContainer != null && inlineContainer.getParent() != null) {
                ((ViewGroup) inlineContainer.getParent()).removeView(inlineContainer);
            }
            inlineContainer = new FrameLayout(act);
            inlineView = new PlayerView(act);
            inlineView.setUseController(true);
            inlineView.setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING);
            inlineView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT);
            inlineContainer.addView(inlineView, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            /* Botao de expandir no canto da view pequena: o toque
               avisa o JS (INLINE_TAP_EVENT), que promove a MESMA
               sessao para a tela cheia via toFullscreen(). */
            TextView expand = new TextView(act);
            expand.setText("⛶");
            expand.setTextColor(0xFFFFFFFF);
            expand.setTextSize(20);
            expand.setGravity(Gravity.CENTER);
            expand.setBackgroundColor(0x66000000);
            expand.setPadding(10, 4, 10, 6);
            FrameLayout.LayoutParams ep = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
            ep.gravity = Gravity.TOP | Gravity.END;
            ep.setMargins(0, 8, 8, 0);
            expand.setLayoutParams(ep);
            expand.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    try {
                        JSONObject o = new JSONObject();
                        o.put("eventType", "INLINE_TAP_EVENT");
                        PlayerSession.emit(o);
                    } catch (Throwable ignored) {}
                }
            });
            inlineContainer.addView(expand);
            root.addView(inlineContainer);
        }
        inlineView.setPlayer(NativePlayerCore.ensurePlayer(act));
        PlayerSession.attachedView = inlineView;
        inlineContainer.setVisibility(View.VISIBLE);
        inlineContainer.bringToFront();
        inlineAttached = true;
    }

    /* Desanexa a view embutida (a sessao continua no player
       compartilhado — quem decide encerrar e o close()/release). */
    private void detachInlineView() {
        try {
            if (inlineView != null) inlineView.setPlayer(null);
            if (PlayerSession.attachedView == inlineView) PlayerSession.attachedView = null;
            if (inlineContainer != null) {
                inlineContainer.setVisibility(View.GONE);
                if (inlineContainer.getParent() != null) {
                    ((ViewGroup) inlineContainer.getParent()).removeView(inlineContainer);
                }
            }
        } catch (Throwable ignored) {}
        inlineAttached = false;
    }

    private int dpToPx(Activity act, double dp) {
        return (int) Math.round(dp * act.getResources().getDisplayMetrics().density);
    }

    /* Posiciona a view embutida no retangulo (dp) que o JS calculou
       sobre o <video> da tela de canais. Largura/altura 0 = esconder
       sem encerrar a sessao. */
    private void applyInlineRect(JSONObject rect) {
        if (inlineContainer == null) return;
        Activity act = cordova.getActivity();
        int w = dpToPx(act, rect.optDouble("width", 0));
        int h = dpToPx(act, rect.optDouble("height", 0));
        if (w <= 0 || h <= 0) {
            inlineContainer.setVisibility(View.GONE);
            return;
        }
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(w, h);
        lp.leftMargin = dpToPx(act, rect.optDouble("x", 0));
        lp.topMargin = dpToPx(act, rect.optDouble("y", 0));
        lp.gravity = Gravity.TOP | Gravity.START;
        inlineContainer.setLayoutParams(lp);
        inlineContainer.setVisibility(View.VISIBLE);
        inlineContainer.bringToFront();
    }

    private boolean handleSetInlineRect(JSONArray data, final CallbackContext callbackContext) {
        final JSONObject rect = data.optJSONObject(0);
        cordova.getActivity().runOnUiThread(new Runnable() {
            @Override public void run() {
                try { if (rect != null) applyInlineRect(rect); } catch (Throwable ignored) {}
            }
        });
        callbackContext.success();
        return true;
    }

    private boolean handleHideInline(final CallbackContext callbackContext) {
        cordova.getActivity().runOnUiThread(new Runnable() {
            @Override public void run() { detachInlineView(); }
        });
        callbackContext.success();
        return true;
    }

    /* Promove a MESMA sessao do player pequeno para a tela cheia: a
       PlayerActivity abre em modo attach (sem recarregar o stream). */
    private boolean handleToFullscreen(final CallbackContext callbackContext) {
        final PlayerActivity existing = PlayerSession.activity;
        if (existing != null && !existing.isFinishing()) {
            callbackContext.success();
            return true;
        }
        if (!NativePlayerCore.hasPlayer()) {
            callbackContext.error("sem sessao no player pequeno");
            return true;
        }
        /* Re-registra o gancho: se o usuario voltar desta tela cheia,
           a sessao retorna a view embutida de novo. */
        registerInlineAttacher();
        final Activity act = cordova.getActivity();
        act.runOnUiThread(new Runnable() {
            @Override public void run() {
                try {
                    detachInlineView();
                    Intent intent = new Intent(act, PlayerActivity.class);
                    intent.putExtra(PlayerActivity.EXTRA_ATTACH_ONLY, true);
                    act.startActivity(intent);
                    callbackContext.success();
                } catch (Throwable t) {
                    try { callbackContext.error(String.valueOf(t.getMessage())); } catch (Throwable ignored) {}
                }
            }
        });
        return true;
    }

    private boolean handleCreatePip(final CallbackContext callbackContext) {
        final PlayerActivity a = PlayerSession.activity;
        /* v28: sem a PlayerActivity viva em primeiro plano (o pedido veio
           com o app principal na frente, ou a tela ja fechou), a resposta
           e uma recusa LIMPA com o motivo — nunca uma tentativa de PiP
           no escuro, que era o que derrubava o app ao clicar na
           janelinha. As demais condicoes (retomada, tocando, faixa da
           razao) quem confere e a propria PlayerActivity.createPIPMode. */
        if (a == null || a.isFinishing()) {
            try {
                JSONObject response = new JSONObject();
                response.put("success", false);
                response.put("message", a == null ? "o player nativo nao esta aberto" : "o player nativo esta fechando");
                callbackContext.success(response);
            } catch (Throwable ignored) {}
            return true;
        }
        a.runOnUiThread(new Runnable() {
            @Override public void run() {
                JSONObject response;
                try {
                    response = a.createPIPMode();
                } catch (Throwable t) {
                    response = new JSONObject();
                    try {
                        response.put("success", false);
                        response.put("message", String.valueOf(t.getMessage()));
                    } catch (Throwable ignored) {}
                }
                callbackContext.success(response);
            }
        });
        return true;
    }

    private boolean isPipSupportedHere() {
        try {
            Activity act = cordova.getActivity();
            return android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O
                    && act.getPackageManager().hasSystemFeature(
                            android.content.pm.PackageManager.FEATURE_PICTURE_IN_PICTURE);
        } catch (Exception e) {
            return false;
        }
    }

    private boolean handleOpenExternal(JSONArray data, final CallbackContext callbackContext) {
        /* Abrir o stream num player externo (VLC, MX Player...) a partir
           do JAVA — nunca navegando a WebView para uma URL intent: (na
           v24 isso derrubava o app). Sem player instalado, quem volta e
           o callback de ERRO (o JS mostra o aviso) e nenhuma excecao
           escapa — o app NAO fecha. Mesmo comportamento da v26.
           v28: o intent vai SEMPRE dentro de um createChooser — sem
           ele, o Android entrega direto ao app PADRAO de video do
           aparelho (no Motorola do usuario, o Google Fotos), que nao
           toca stream e devolve "Nao e possivel reproduzir este
           video". Com o seletor forcado, o usuario escolhe um player
           de verdade (VLC, MX Player...) toda vez. */
        final String extUrl = data.optString(0, null);
        cordova.getActivity().runOnUiThread(new Runnable() {
            @Override public void run() {
                JSONObject response = new JSONObject();
                try {
                    if (extUrl == null || extUrl.length() == 0) {
                        throw new ActivityNotFoundException("empty url");
                    }
                    Intent intent = new Intent(Intent.ACTION_VIEW);
                    intent.setDataAndType(Uri.parse(extUrl), "video/*");
                    Intent chooser = Intent.createChooser(intent, "Abrir video com");
                    cordova.getActivity().startActivity(chooser);
                    response.put("success", true);
                    callbackContext.success(response);
                } catch (ActivityNotFoundException e) {
                    try {
                        response.put("success", false);
                        response.put("message", "no external player");
                    } catch (Exception ignored) {}
                    callbackContext.error(response);
                } catch (Exception e) {
                    try {
                        response.put("success", false);
                        response.put("message", String.valueOf(e.getMessage()));
                    } catch (Exception ignored) {}
                    callbackContext.error(response);
                }
            }
        });
        return true;
    }

    @Override
    public void onDestroy() {
        // Se o app esta fechando de verdade, a tela do player vai junto.
        PlayerActivity a = PlayerSession.activity;
        if (a != null) {
            try { a.finish(); } catch (Exception ignored) {}
        }
        try { detachInlineView(); } catch (Throwable ignored) {}
        PlayerSession.eventCallback = null;
        super.onDestroy();
    }
}
