package com.willplayer.nativeplayer;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;

import org.apache.cordova.CallbackContext;
import org.apache.cordova.CordovaPlugin;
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

    @Override
    public boolean execute(String action, JSONArray data, CallbackContext callbackContext) {
        try {
            if (action.equals("show")) {
                return handleShow(data, callbackContext);
            } else if (action.equals("close")) {
                runOnPlayerActivity(new ActivityAction() {
                    @Override public void run(PlayerActivity a) { a.closeFromJs(); }
                });
                callbackContext.success();
                return true;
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
                runOnPlayerActivity(new ActivityAction() {
                    @Override public void run(PlayerActivity a) { a.play(); }
                });
                callbackContext.success();
                return true;
            } else if (action.equals("pause")) {
                runOnPlayerActivity(new ActivityAction() {
                    @Override public void run(PlayerActivity a) { a.pause(); }
                });
                callbackContext.success();
                return true;
            } else if (action.equals("playPause")) {
                runOnPlayerActivity(new ActivityAction() {
                    @Override public void run(PlayerActivity a) { a.playPause(); }
                });
                callbackContext.success();
                return true;
            } else if (action.equals("stop")) {
                runOnPlayerActivity(new ActivityAction() {
                    @Override public void run(PlayerActivity a) { a.stopPlayback(); }
                });
                callbackContext.success();
                return true;
            } else if (action.equals("seekTo")) {
                final long ms = data.optLong(0, 0);
                runOnPlayerActivity(new ActivityAction() {
                    @Override public void run(PlayerActivity a) { a.seekTo(ms); }
                });
                callbackContext.success();
                return true;
            } else if (action.equals("seekBy")) {
                final long ms = data.optLong(0, 0);
                runOnPlayerActivity(new ActivityAction() {
                    @Override public void run(PlayerActivity a) { a.seekBy(ms); }
                });
                callbackContext.success();
                return true;
            } else if (action.equals("setPlaybackSpeed")) {
                final float speed = (float) data.optDouble(0, 1.0);
                runOnPlayerActivity(new ActivityAction() {
                    @Override public void run(PlayerActivity a) { a.setPlaybackSpeed(speed); }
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
        PlayerSession.resetSnapshot();
        cordova.getActivity().runOnUiThread(new Runnable() {
            @Override public void run() {
                try {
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
        PlayerSession.eventCallback = null;
        super.onDestroy();
    }
}
