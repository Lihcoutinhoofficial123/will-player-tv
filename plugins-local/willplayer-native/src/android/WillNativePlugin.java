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
            } else if (action.equals("attachInline")) {
                return handleAttachInline(data, callbackContext);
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
        /* v34: um show() de tela cheia e uma sessao NOVA e NAO esta
           ancorada no player pequeno — ponto. A v32 honrava o
           returnToInline do show() e registrava o anexador da view
           embutida JA NA ABERTURA; com essa mudanca de ciclo de vida,
           TODO stream passou a morrer com SOURCE 403 aos ~4s no
           servidor de 1 conexao do usuario (na v31, que nunca
           ancorava a abertura, o mesmo servidor tocava sessoes
           longas). A auditoria da v34 nao achou UMA linha do
           mecanismo disparando carga/conexao extra — o anexador em si
           e um Runnable inerte, so executado no onDestroy em modo
           detach — entao o contorno e ESTRUTURAL: na abertura nao se
           registra anexador nenhum e nenhum estado ancorado nasce
           (nem o parametro e lido); a continuacao no player pequeno
           virou PREGUICOSA (lazy): so no momento do Voltar, se o JS
           decidir que ha caixa de mini atras, ele chama a acao
           attachInline, que registra o anexador NAQUELA hora e manda
           a Activity fechar em modo detach — sobre o player vivo,
           sem carga nova (ver handleAttachInline). Durante a sessao
           de tela cheia, rede e ciclo de vida sao os da v31. */
        PlayerSession.returnToInline = false;
        PlayerSession.detachToInline = false;
        PlayerSession.inlineAttacher = null;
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
        /* v40: a política de encaixe nasce com a sessão embutida —
           'fill' = a superfície COBRE a caixa (ver PlayerSession). */
        PlayerSession.inlineFitFill = "fill".equals(params.optString("fit", ""));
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
                            /* v34: regra da v31 restaurada — sessao e
                               "a mesma" sempre que o player nao esta
                               IDLE. A conta da v32 (so READY/BUFFERING)
                               fazia o attach de uma sessao ENDED
                               REPREPARAR o stream (uma carga a mais no
                               mesmo servidor de 1 conexao). E a mesma
                               regra que o attachInline (o attach
                               preguicoso do Voltar) aplica. */
                            sameSession = NativePlayerCore.player.getPlaybackState()
                                    != androidx.media3.common.Player.STATE_IDLE;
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
            /* v40: no modo COBRIR a view embutida é MAIOR que a caixa
               num dos eixos — quem corta o excesso é o próprio
               contêiner (clipChildren é o padrão do ViewGroup; fica
               explícito aqui para a geometria não depender de padrão). */
            inlineContainer.setClipChildren(true);
            /* v38: o contêiner absorve os toques que sobram na caixa
               (as faixas do letterbox, fora da view já encaixada) —
               antes quem absorvia era a própria PlayerView em
               MATCH_PARENT; sem isto o toque vazaria para a WebView
               atrás nas faixas pretas. Os filhos (a view e o botão
               ⛶) recebem os toques deles primeiro, como sempre. */
            inlineContainer.setClickable(true);
            inlineView = new PlayerView(act);
            inlineView.setUseController(true);
            inlineView.setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING);
            /* v38: FILL, não FIT — quem carrega a proporção na view
               embutida é o LayoutParams dela (NativePlayerCore.
               fitInlineView, com a rotação do stream contada). Com
               FIT, o AspectRatioFrameLayout do Media3 refazia a conta
               por dentro (largura × razão-de-pixel ÷ altura, SEM a
               rotação — bytecode do media3-ui 1.8.0) e a superfície
               desalinhava em ALGUNS filmes dentro do quadradinho. */
            inlineView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FILL);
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
        /* v38: registra QUAL é a view embutida — o NativePlayerCore a
           distingue da view da tela cheia para aplicar nela o encaixe
           próprio (fitInlineView) a cada mudança de tamanho do vídeo. */
        PlayerSession.inlineView = inlineView;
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
            if (PlayerSession.inlineView == inlineView) PlayerSession.inlineView = null; /* v38 */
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
        /* v40: a flag 'fit' pode vir em qualquer retângulo (o do
           showInline e o de cada setInlineRect da sincronia) — a
           política da sessão é atualizada ANTES de qualquer retorno,
           para o encaixe calculado logo abaixo já valer por ela. */
        if (rect != null && rect.has("fit")) {
            PlayerSession.inlineFitFill = "fill".equals(rect.optString("fit", ""));
        }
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
        /* v38: a caixa (re)assentou neste retângulo — recalcula o
           encaixe da view dentro dela com o tamanho de vídeo atual
           (quando o tamanho do vídeo muda, quem recalcula é o
           NativePlayerCore.onVideoSizeChanged; as duas pontas chamam
           o mesmo fitInlineView). */
        NativePlayerCore.fitInlineView(inlineView, w, h);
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

    /* v34: ATTACH PREGUICOSO (lazy) — a continuacao da sessao de tela
       cheia no player pequeno, pedida pelo JS SOMENTE no momento do
       Voltar (a PlayerActivity consulta o app via MODE_EVENT 'back'
       antes de fechar; ver PlayerActivity.onBackPressed).
       Na v32 a ancora nascia na ABERTURA (handleShow registrava o
       anexador e ligava returnToInline) e todo stream morreu com 403
       aos ~4s; na v34 a abertura e identica a da v31 (nenhum anexador,
       nenhum estado ancorado) e TUDO acontece aqui, uma unica vez,
       com a sessao ja viva:
         1. confere que e a MESMA sessao (a regra da v31: player
            existe, a URL confere e o estado nao e IDLE — ENDED
            incluido, sem repreparar nada);
         2. registra o anexador AGORA e marca o retorno ao pequeno;
         3. manda a PlayerActivity fechar em modo detach
            (detachToInlineNow) — o onDestroy dela roda o anexador,
            que pousa a view embutida sobre o player VIVO.
       NENHUMA carga acontece neste caminho: NativePlayerCore.load()
       nao e chamado, nenhuma conexao nova abre. Se a sessao nao for
       a mesma (player parado/liberado, URL trocada), responde ERRO e
       o JS cai no close() de sempre.

       v37: A CHECAGEM RODA NA UI THREAD — era esse o defeito. A v36
       lia NativePlayerCore.player.getPlaybackState() DIRETO daqui, e
       o execute() do Cordova roda numa thread de FUNDO: o Media3
       confere a thread de aplicacao em todo acesso ao player
       (ExoPlayerImpl.verifyApplicationThread) e lanca
       IllegalStateException fora dela. O catch engolia a excecao e
       TODA sessao nascida em show() era recusada com "a sessao nao e
       a mesma" (log da v36, 2026-12-06 15:15/15:16/15:28: 3 de 3).
       Quem nascia no pequeno nunca passava por aqui (a Activity
       desanexa direto pelo returnToInline) e a checagem gemea do
       handleShowInline sempre rodou dentro de runOnUiThread — por
       isso so a sessao de tela cheia quebrava. Agora a decisao
       inteira (confere + anexa) roda na UI thread, como no
       handleShowInline, e cada recusa sai com o MOTIVO concreto na
       mensagem — o app grava a mensagem do plugin no log de
       diagnostico, entao o motivo aparece no log do usuario. */
    private boolean handleAttachInline(JSONArray data, final CallbackContext callbackContext) throws JSONException {
        JSONObject params = data.optJSONObject(0);
        final String url = params != null ? params.optString("url", "") : "";
        /* v40: o pouso também carrega a política de encaixe — a sessão
           que volta ao pequeno continua COBRINDO a caixa. */
        final String fit = params != null ? params.optString("fit", "") : "";
        cordova.getActivity().runOnUiThread(new Runnable() {
            @Override public void run() {
                final PlayerActivity a = PlayerSession.activity;
                if (a == null || a.isFinishing() || !NativePlayerCore.hasPlayer()) {
                    callbackContext.error("attachInline: sem sessao de tela cheia viva (activity="
                            + (a == null ? "nenhuma" : (a.isFinishing() ? "fechando" : "ok"))
                            + ", player=" + (NativePlayerCore.hasPlayer() ? "ok" : "nenhum") + ")");
                    return;
                }
                final int state;
                try {
                    state = NativePlayerCore.player.getPlaybackState();
                } catch (Throwable t) {
                    callbackContext.error("attachInline: falha ao conferir a sessao ("
                            + NativePlayerCore.rootMessage(t) + ")");
                    return;
                }
                if (state == androidx.media3.common.Player.STATE_IDLE) {
                    callbackContext.error("attachInline: o player ja encerrou (STATE_IDLE) — nada a anexar");
                    return;
                }
                if (url != null && url.length() > 0 && !url.equals(NativePlayerCore.currentUrl)) {
                    callbackContext.error("attachInline: a URL pedida nao e a da sessao viva — nada a anexar");
                    return;
                }
                /* E a mesma sessao (regra da v31: player nao-IDLE,
                   ENDED incluido, URL igual quando informada): registra
                   o anexador AGORA e fecha a tela em modo detach. */
                PlayerSession.inlineFitFill = "fill".equals(fit); /* v40 */
                registerInlineAttacher();
                PlayerSession.returnToInline = true;
                try { a.detachToInlineNow(); } catch (Throwable ignored) {}
                callbackContext.success();
            }
        });
        return true;
    }

    /* Promove a MESMA sessao do player pequeno para a tela cheia: a
       PlayerActivity abre em modo attach (sem recarregar o stream). */
    private boolean handleToFullscreen(final CallbackContext callbackContext) {
        final PlayerActivity existing = PlayerSession.activity;
        if (existing != null && !existing.isFinishing()) {
            /* v38: se a Activity está na JANELINHA (PiP vindo do gesto
               Home/onUserLeaveHint) e o app pede a tela cheia, o
               retorno seco a deixaria presa no canto: um intent
               attach-only com REORDER_TO_FRONT traz a task para a
               frente e o sistema tira a Activity do PiP — ela expande
               DIRETO para a tela cheia (a Activity é singleTop:
               recebe onNewIntent, sem instância nova e sem recarga).
               Fora do PiP, o retorno de sempre (a tela cheia já é
               ela mesma). */
            if (existing.isInPip()) {
                final Activity act = cordova.getActivity();
                act.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        try {
                            Intent intent = new Intent(act, PlayerActivity.class);
                            intent.putExtra(PlayerActivity.EXTRA_ATTACH_ONLY, true);
                            intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
                            act.startActivity(intent);
                        } catch (Throwable ignored) {}
                    }
                });
            }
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
