package com.willplayer.nativeplayer;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;

import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.Timeline;
import androidx.media3.common.VideoSize;
import androidx.media3.datasource.DataSource;
import androidx.media3.datasource.DefaultDataSource;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.DefaultLoadControl;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.exoplayer.ExoPlaybackException;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.PlayerView;

import org.json.JSONObject;

/**
 * v31: o DONO do ExoPlayer — um player só, compartilhado entre a tela
 * cheia (PlayerActivity) e a view embutida na MainActivity (o player
 * pequeno da tela de canais).
 *
 * Antes (até a v30) o player nascia e morria dentro da PlayerActivity:
 * sair da tela cheia encerrava a sessão e o mini player da WebView —
 * que nesses servidores leva 403 — era a única alternativa. Agora o
 * player vive aqui (contexto da aplicação, sem vazar Activity): quem
 * muda é só a VIEW anexada (PlayerView da Activity ou a embutida).
 * Trocar de view NÃO cria conexão nova — a mesma sessão continua, o
 * que também respeita o limite de 1 conexão dos painéis Xtream.
 *
 * Os eventos (TIMEUPDATE / STATE_CHANGED / TIMELINE / PLAYER_ERROR)
 * nascem do listener registrado aqui e saem pela PlayerSession.emit —
 * valem para qualquer view anexada, no mesmo formato de sempre.
 */
public class NativePlayerCore {

    /* User-Agent das requisições de stream — um UA comum de navegador
       Android. Painéis Xtream recusam/limitam UAs vazios ou
       desconhecidos; o UA próprio antigo ("WillPlayerTV") era um
       candidato a bloqueio. (Até a v30 esta constante morava na
       PlayerActivity; o comportamento é o mesmo.) */
    public static final String STREAM_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36";

    public static volatile ExoPlayer player;
    public static volatile String currentUrl = null;

    private static Context appContext;
    private static Handler timeHandler;
    private static Runnable timeRunnable;

    /* ------------------------------------------------------------------ */
    /* Criação                                                             */
    /* ------------------------------------------------------------------ */

    /* Monta o ExoPlayer com a extensão FFmpeg em modo PREFER (AC3/E-AC3);
       se a extensão FALHAR ao carregar — classe ou .so indisponível no
       aparelho, o que lança Exception ou até Error — cai para os
       renderers PADRÃO do Media3 em vez de quebrar a abertura. */
    private static ExoPlayer buildPlayerWithRenderers(Context ctx, boolean ffmpegPrefer) {
        DefaultRenderersFactory renderersFactory = new DefaultRenderersFactory(ctx)
                .setExtensionRendererMode(ffmpegPrefer
                        ? DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
                        : DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF);
        return new ExoPlayer.Builder(ctx)
                .setRenderersFactory(renderersFactory)
                .setLoadControl(fastLoadControl())
                .build();
    }

    /* Abertura rápida: o vídeo começa com ~1,5s de buffer em vez de
       esperar o padrão maior; depois de um engasgo, retoma com 3s. Os
       buffers de fundo seguem generosos (15s mínimo / 40s máximo) para
       o ao vivo não ficar travando. */
    private static DefaultLoadControl fastLoadControl() {
        return new DefaultLoadControl.Builder()
                .setBufferDurationsMs(15000, 40000, 1500, 3000)
                .build();
    }

    public static synchronized ExoPlayer ensurePlayer(Context ctx) {
        if (player != null) return player;
        appContext = ctx.getApplicationContext();
        ExoPlayer built = null;
        try { built = buildPlayerWithRenderers(appContext, true); } catch (Throwable t) { built = null; }
        if (built == null) built = buildPlayerWithRenderers(appContext, false);
        player = built;
        player.setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build(), true);
        /* O wake lock de rede exige android.permission.WAKE_LOCK
           (declarada no plugin.xml desde a v28). Mesmo com a permissão,
           a chamada fica isolada: se falhar, o vídeo toca sem o lock. */
        try { player.setWakeMode(C.WAKE_MODE_NETWORK); } catch (Throwable ignored) {}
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
                /* Assim que o tamanho REAL do vídeo chega, reafirma o
                   FIT na view anexada — a proporção certa entra de uma
                   vez, sem o esticar-passageiro do estado inicial.
                   v38: na view EMBUTIDA quem manda na geometria é o
                   fitInlineView (o letterbox no LayoutParams da
                   própria view, com a rotação do stream contada) —
                   reafirmar o FIT nela religaria a conta do
                   AspectRatioFrameLayout do Media3, que ignora a
                   rotação (ver fitInlineView). Na tela cheia segue o
                   FIT de sempre, intocado. */
                try {
                    PlayerView attached = PlayerSession.attachedView;
                    if (attached != null) {
                        if (attached == PlayerSession.inlineView) {
                            View parent = (View) attached.getParent();
                            fitInlineView(attached,
                                    parent != null ? parent.getWidth() : 0,
                                    parent != null ? parent.getHeight() : 0);
                        } else {
                            attached.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT);
                        }
                    }
                } catch (Throwable ignored) {}
                updateSnapshot();
            }

            @Override
            public void onPlayerError(PlaybackException error) {
                updateSnapshot();
                PlayerSession.emit(errorEvent(error));
            }
        });
        return player;
    }

    public static boolean hasPlayer() { return player != null; }

    /* ------------------------------------------------------------------ */
    /* v38: encaixe EXATO da view embutida no quadradinho do player       */
    /* pequeno (a caixa do detalhe / da tela de canais)                    */
    /* ------------------------------------------------------------------ */

    /* A geometria da superfície embutida NÃO pode depender do
       AspectRatioFrameLayout do Media3. Provado no bytecode do
       media3-ui 1.8.0: PlayerView.updateAspectRatio() calcula a razão
       como largura × pixelWidthHeightRatio ÷ altura — a ROTAÇÃO do
       stream (VideoSize.unappliedRotationDegrees) não é lida em
       NENHUM lugar do media3-ui; e o ComponentListener do PlayerView
       ignora o evento de tamanho quando o player está IDLE. A
       SurfaceView, por si, não preserva proporção: o compositor
       estica o buffer para o retângulo da superfície. Resultado no
       aparelho: a maioria dos filmes (16:9, sem rotação) encaixava
       no quadradinho do detalhe, e os demais (com rotação, ou cuja
       razão interna divergia) nasciam transpostos/deslocados dentro
       da caixa — "não é todos, só alguns" (relato dele na v37).
       O encaixe aqui é NOSSO e determinístico: a view embutida roda
       em RESIZE_MODE_FILL (a superfície preenche a view, sem conta
       de aspecto interna) e o LETTERBOX vai no LayoutParams da view,
       centrado na caixa, calculado do VideoSize do player COM a
       rotação (90°/270° transpoem a razão de exibição) e com a
       razão de pixel. A view nunca passa da caixa nem sai do centro;
       as faixas pretas são o fundo da própria caixa (preto, como o
       placeholder). Sem tamanho de vídeo conhecido, a view ocupa a
       caixa inteira. Chamado de duas pontas: applyInlineRect do
       plugin (a caixa mudou) e onVideoSizeChanged (o vídeo mudou).

       v40: a conta acima é o modo FIT. Com PlayerSession.
       inlineFitFill ligado (a flag 'fill' que o JS manda nas
       chamadas embutidas), a conta é a INVERSA (COBRIR): a view é
       dimensionada para COBRIR a caixa — maior que ela no eixo que
       sobra — e o contêiner corta o excesso (clipChildren). Motivo:
       com as caixas agora em 16:9 de verdade (CSS aspect-ratio no
       #vbox/#vboxVod), o FIT deixava a superfície menor que a caixa
       para qualquer feed fora de 16:9 (e a caixa antiga, de altura
       fixa, nem 16:9 era) — o usuário via o fundo do app em volta
       do vídeo no player pequeno, no Ao Vivo e no detalhe. COBRIR
       é o comportamento dos players de referência e o pedido dele
       para TODO player pequeno; a tela cheia segue no FIT. */
    public static void fitInlineView(PlayerView view, int boxW, int boxH) {
        if (view == null) return;
        if (boxW <= 0 || boxH <= 0) {
            /* caixa ainda não medida neste caminho: usa a do pai */
            try {
                View parent = (View) view.getParent();
                if (parent != null) { boxW = parent.getWidth(); boxH = parent.getHeight(); }
            } catch (Throwable ignored) {}
        }
        if (boxW <= 0 || boxH <= 0) return;
        int targetW = boxW, targetH = boxH;
        try {
            if (player != null) {
                VideoSize vs = player.getVideoSize();
                if (vs != null && vs.width > 0 && vs.height > 0) {
                    double par = vs.pixelWidthHeightRatio > 0 ? vs.pixelWidthHeightRatio : 1.0;
                    double dispW = vs.width * par;
                    double dispH = vs.height;
                    if (vs.unappliedRotationDegrees == 90 || vs.unappliedRotationDegrees == 270) {
                        double t = dispW; dispW = dispH; dispH = t;
                    }
                    double aspect = dispW / dispH;
                    if (PlayerSession.inlineFitFill) {
                        /* v40 COBRIR (fill/crop): a conta INVERTIDA do
                           FIT — a view fica MAIOR que a caixa no eixo
                           que sobra e o contêiner corta o excesso
                           (clipChildren), centrada como sempre. A
                           caixa é coberta inteira, sem faixa nenhuma:
                           é o que os outros players fazem no player
                           pequeno e o que o usuário pediu ("cobrir
                           certinho") para a prévia do Ao Vivo E para
                           o mini do detalhe. */
                        if ((double) boxW / (double) boxH > aspect) {
                            targetW = boxW;
                            targetH = (int) Math.round(boxW / aspect);
                        } else {
                            targetH = boxH;
                            targetW = (int) Math.round(boxH * aspect);
                        }
                        if (targetW < boxW) targetW = boxW;
                        if (targetH < boxH) targetH = boxH;
                    } else {
                        /* FIT clássico (v38): a view cabe INTEIRA na
                           caixa, centrada, com letterbox — nunca passa
                           da caixa em nenhum eixo. */
                        if ((double) boxW / (double) boxH > aspect) {
                            targetH = boxH;
                            targetW = (int) Math.round(boxH * aspect);
                        } else {
                            targetW = boxW;
                            targetH = (int) Math.round(boxW / aspect);
                        }
                        if (targetW > boxW) targetW = boxW;
                        if (targetH > boxH) targetH = boxH;
                    }
                    if (targetW < 1) targetW = 1;
                    if (targetH < 1) targetH = 1;
                }
            }
        } catch (Throwable ignored) {
            targetW = boxW; targetH = boxH;
        }
        try {
            android.view.ViewGroup.LayoutParams lp = view.getLayoutParams();
            if (lp instanceof FrameLayout.LayoutParams) {
                FrameLayout.LayoutParams flp = (FrameLayout.LayoutParams) lp;
                if (flp.width != targetW || flp.height != targetH || flp.gravity != Gravity.CENTER) {
                    flp.width = targetW;
                    flp.height = targetH;
                    flp.gravity = Gravity.CENTER;
                    view.setLayoutParams(flp);
                }
            } else {
                FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(targetW, targetH);
                flp.gravity = Gravity.CENTER;
                view.setLayoutParams(flp);
            }
        } catch (Throwable ignored) {}
    }

    /* ------------------------------------------------------------------ */
    /* Carga do stream                                                     */
    /* ------------------------------------------------------------------ */

    /* Prepara o stream no player compartilhado. Qualquer falha vira um
       PLAYER_ERROR_EVENT com a mensagem real (o app mostra no overlay e
       registra no log) — nunca uma exceção solta. */
    public static void load(Context ctx, String url, long seekTo, boolean autoPlay) {
        try {
            loadInternal(ctx, url, seekTo, autoPlay);
        } catch (Throwable t) {
            emitErrorEvent("UNEXPECTED", "o player nativo nao conseguiu preparar o video: " + rootMessage(t));
        }
    }

    private static void loadInternal(Context ctx, String url, long seekTo, boolean autoPlay) {
        ExoPlayer p = ensurePlayer(ctx);
        if (url == null || url.length() == 0) return;
        Context useCtx = appContext != null ? appContext : ctx.getApplicationContext();

        /* A fonte de dados depende do ESQUEMA do endereço. Arquivo LOCAL
           (file/content — gravação feita no app, download salvo no
           aparelho) NÃO pode passar pela fábrica HTTP: o
           DefaultHttpDataSource tentava abrir o file:// como se fosse
           HTTP e o player morria com "FileURLConnection cannot be cast
           to HttpURLConnection" (log da v29). Para file/content, a
           fábrica padrão do Media3; para http/https, a fábrica HTTP. */
        String scheme = null;
        try { scheme = Uri.parse(url).getScheme(); } catch (Throwable ignored) {}
        boolean isHttp = scheme == null || "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme);
        DataSource.Factory dataSourceFactory;
        if (isHttp) {
            /* Fábrica HTTP do stream —
               - User-Agent comum de navegador (STREAM_USER_AGENT);
               - setAllowCrossProtocolRedirects(true): servidores
                 Xtream respondem 302 trocando http<->https e de host;
                 sem isto o Media3 para no redirect;
               - timeouts curtos para a falha aparecer rápido no overlay
                 em vez de uma tela preta longa. */
            dataSourceFactory = new DefaultHttpDataSource.Factory()
                    .setUserAgent(STREAM_USER_AGENT)
                    .setAllowCrossProtocolRedirects(true)
                    .setConnectTimeoutMs(15000)
                    .setReadTimeoutMs(30000);
        } else {
            dataSourceFactory = new DefaultDataSource.Factory(useCtx);
        }

        MediaItem.Builder itemBuilder = new MediaItem.Builder().setUri(url);
        String mime = mimeTypeFor(url);
        if (mime != null) itemBuilder.setMimeType(mime);
        MediaItem mediaItem = itemBuilder.build();

        DefaultMediaSourceFactory mediaSourceFactory = new DefaultMediaSourceFactory(useCtx)
                .setDataSourceFactory(dataSourceFactory);
        /* Troca de filme/canal: stop() ANTES de trocar a fonte — libera
           a fonte anterior e ENCERRA a conexão HTTP dela. Painel Xtream
           costuma aceitar 1 conexão por usuário: abrir o stream novo
           com o antigo ainda aberto recebia recusa do servidor. */
        try { p.stop(); } catch (Throwable ignored) {}
        p.setMediaSource(mediaSourceFactory.createMediaSource(mediaItem));
        p.prepare();
        if (seekTo > 0) p.seekTo(seekTo);
        p.setPlayWhenReady(autoPlay);
        currentUrl = url;
        updateSnapshot();
        /* v34 (diagnostico herdado da v33): CADA preparo de stream
           emite um LOAD_EVENT — o JS o grava no log da tela (linha
           "CARGA") com a superficie onde a carga aconteceu. E a prova
           contavel, no proximo log do usuario, de quantas cargas cada
           abertura faz — e de que o attach preguicoso do Voltar
           (attachInline) faz ZERO cargas novas. */
        try {
            JSONObject lev = new JSONObject();
            lev.put("eventType", "LOAD_EVENT");
            lev.put("url", url);
            lev.put("surface", (ctx instanceof PlayerActivity) ? "tela cheia" : "player pequeno");
            PlayerSession.emit(lev);
        } catch (Throwable ignored) {}
    }

    /** Ajuda o Media3 a escolher a fonte certa mesmo quando a URL do
     *  servidor não termina com a extensão esperada. */
    private static String mimeTypeFor(String url) {
        String u = url.toLowerCase();
        int q = u.indexOf('?');
        String path = q >= 0 ? u.substring(0, q) : u;
        if (path.contains(".m3u8")) return MimeTypes.APPLICATION_M3U8;
        if (path.contains(".mpd")) return MimeTypes.APPLICATION_MPD;
        if (path.contains(".ism")) return MimeTypes.APPLICATION_SS;
        return null; // .ts/.mkv/.mp4 etc.: a fábrica padrão resolve pelo extrator
    }

    /* ------------------------------------------------------------------ */
    /* Controles                                                           */
    /* ------------------------------------------------------------------ */

    /* Todos os controles chamados pelo plugin rodam blindados — uma
       falha num seek/troca de faixa não pode derrubar o processo. */
    public static void play() { try { if (player != null) player.play(); } catch (Throwable ignored) {} }
    public static void pause() { try { if (player != null) player.pause(); } catch (Throwable ignored) {} }

    public static void playPause() {
        try {
            if (player == null) return;
            if (player.isPlaying()) player.pause(); else player.play();
        } catch (Throwable ignored) {}
    }

    public static void stopPlayback() {
        try { if (player != null) player.stop(); } catch (Throwable ignored) {}
    }

    public static void seekTo(long ms) {
        try { if (player != null) player.seekTo(Math.max(0, ms)); } catch (Throwable ignored) {}
    }

    public static void seekBy(long ms) {
        try { if (player != null) player.seekTo(Math.max(0, player.getCurrentPosition() + ms)); } catch (Throwable ignored) {}
    }

    public static void setPlaybackSpeed(float speed) {
        try { if (player != null && speed > 0) player.setPlaybackSpeed(speed); } catch (Throwable ignored) {}
    }

    public static boolean isPlaying() {
        try { return player != null && player.isPlaying(); } catch (Throwable ignored) { return false; }
    }

    /** Encerra a sessão de verdade: para os TIMEUPDATEs e libera o
     *  player (a próxima abertura cria outro). Chamado no fechamento
     *  real da sessão — NUNCA na troca de view (tela cheia ↔ pequeno). */
    public static synchronized void release() {
        stopTimeUpdates();
        if (player != null) {
            try { player.release(); } catch (Throwable ignored) {}
            player = null;
        }
        currentUrl = null;
        PlayerSession.resetSnapshot();
    }

    /* ------------------------------------------------------------------ */
    /* Retrato (snapshot) + eventos                                        */
    /* ------------------------------------------------------------------ */

    public static void updateSnapshot() {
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
        } catch (Throwable ignored) {}
    }

    public static String rootMessage(Throwable t) {
        Throwable root = t;
        while (root != null && root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        String m = root != null ? root.getMessage() : null;
        if (m == null || m.length() == 0) m = root != null ? root.getClass().getSimpleName() : "erro desconhecido";
        return m;
    }

    public static void emitErrorEvent(String errorType, String message) {
        try {
            JSONObject o = new JSONObject();
            o.put("eventType", "PLAYER_ERROR_EVENT");
            o.put("errorType", errorType != null ? errorType : "UNEXPECTED");
            o.put("errorMessage", message != null ? message : "erro desconhecido");
            PlayerSession.emit(o);
        } catch (Throwable ignored) {}
    }

    public static JSONObject stateEvent() {
        JSONObject o = PlayerSession.statePayload();
        try {
            o.put("controllerVisible",
                    PlayerSession.attachedView != null && PlayerSession.attachedView.isControllerFullyVisible());
        } catch (Exception ignored) {}
        return o;
    }

    public static JSONObject timelineEvent(Timeline timeline) {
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

    public static JSONObject errorEvent(PlaybackException error) {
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

    /* ------------------------------------------------------------------ */
    /* TIMEUPDATE (1x por segundo enquanto a sessão vive)                  */
    /* ------------------------------------------------------------------ */

    public static void startTimeUpdates() {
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

    public static void stopTimeUpdates() {
        if (timeHandler != null && timeRunnable != null) {
            timeHandler.removeCallbacks(timeRunnable);
        }
        timeHandler = null;
        timeRunnable = null;
    }
}
