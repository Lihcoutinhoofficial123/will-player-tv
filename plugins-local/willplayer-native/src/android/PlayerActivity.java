package com.willplayer.nativeplayer;

import android.app.Activity;
import android.app.AppOpsManager;
import android.app.PictureInPictureParams;
import android.net.Uri;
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

    /* v28: User-Agent das requisicoes de stream — um UA comum de
       navegador Android. Paineis Xtream recusam/limitam UAs vazios ou
       desconhecidos; o UA proprio antigo ("WillPlayerTV") era um
       candidato a bloqueio. Vale para TODA requisicao do player (o
       extra do JS e ignorado de proposito: o comportamento tem que ser
       o mesmo em qualquer fluxo). */
    private static final String STREAM_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36";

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
    /* v28: a Activity esta retomada/em primeiro plano? O PiP so pode ser
       pedido nesse estado — fora dele o Android lanca IllegalStateException. */
    private boolean activityResumed = false;

    /* ------------------------------------------------------------------ */
    /* Ciclo de vida                                                       */
    /* ------------------------------------------------------------------ */

    /* v28: NENHUMA falha de runtime aqui pode matar o processo (foi o que
       derrubou a v27 no aparelho: excecao sem try/catch no caminho de
       abertura do player = o app fechava inteiro). Qualquer Throwable na
       abertura vira um PLAYER_ERROR_EVENT com a mensagem REAL (o app
       mostra o erro no overlay e registra no log) e a tela fecha limpa
       pelo finish() — o STOP_EVENT do onDestroy roda a faxina do JS. */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        PlayerSession.activity = this;
        PlayerSession.resetSnapshot();
        try {
            playerView = new PlayerView(this);
            playerView.setUseController(true);
            playerView.setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING);
            playerView.setKeepScreenOn(true);
            setContentView(playerView);

            /* v29: o modo imersivo (esconder as barras do sistema) roda
               DEPOIS do setContentView — na v28 ele rodava ANTES e o
               caminho do WindowInsetsController batia na DecorView
               ainda nula neste aparelho: NullPointerException que
               abortava a abertura inteira (o print do usuario mostrou o
               erro exato). E o applyImmersive e blindado por dentro:
               mesmo se ele falhar, a abertura segue. */
            applyFullscreen();

            buildPlayer();
            loadFromIntent(getIntent());
            startTimeUpdates();
        } catch (Throwable t) {
            emitErrorEvent("UNEXPECTED", "o player nativo nao conseguiu abrir: " + rootMessage(t));
            try { finish(); } catch (Throwable ignored) {}
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        try {
            setIntent(intent);
            stopSent = false;
            loadFromIntent(intent);
        } catch (Throwable t) {
            emitErrorEvent("UNEXPECTED", "o player nativo nao conseguiu trocar o video: " + rootMessage(t));
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        activityResumed = true;
    }

    @Override
    protected void onPause() {
        activityResumed = false;
        super.onPause();
    }

    @Override
    public void onBackPressed() {
        // Unico gesto que fecha a tela (alem do close() vindo do JS):
        // entrega a posicao final + STOP_EVENT e termina a Activity.
        try { emitFinalAndStop(); } catch (Throwable ignored) {}
        try { finish(); } catch (Throwable ignored) {}
    }

    @Override
    protected void onDestroy() {
        try { stopTimeUpdates(); } catch (Throwable ignored) {}
        if (player != null) {
            try { updateSnapshot(); } catch (Throwable ignored) {}
            try { player.release(); } catch (Throwable ignored) {}
            player = null;
        }
        // Se a Activity morreu sem passar pelo Voltar (ex.: close() do JS
        // chamou finish() direto), o STOP_EVENT sai daqui — uma vez so.
        try { emitFinalAndStop(); } catch (Throwable ignored) {}
        if (PlayerSession.activity == this) PlayerSession.activity = null;
        super.onDestroy();
    }

    @Override
    public void onUserLeaveHint() {
        super.onUserLeaveHint();
        // Usuario apertou Home/recents com o video tocando: entra na
        // janelinha (se o aparelho/app permitir). Sem video tocando, nao.
        try {
            if (!isFinishing() && player != null && player.isPlaying()) {
                enterPipInternal();
            }
        } catch (Throwable ignored) {}
    }

    @Override
    public void onPictureInPictureModeChanged(boolean isInPictureInPictureMode, Configuration newConfig) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig);
        // Na janelinha os controles somem (o sistema mostra os dele).
        if (playerView != null) playerView.setUseController(!isInPictureInPictureMode);
    }

    /* v29: o "chrome" da janela (tela cheia / esconder as barras do
       sistema) em camadas que NUNCA abortam a abertura do player:
       - applyFullscreen(): so a flag FLAG_KEEP_SCREEN_ON (nao depende
         da DecorView) + a chamada do modo imersivo;
       - applyImmersive(): esconder as barras. So e chamado DEPOIS do
         setContentView (a DecorView ja existe) e reaplicado no
         onWindowFocusChanged. Tudo com null-check e try/catch proprios:
         se o caminho novo (WindowInsetsController) falhar ou devolver
         nulo, cai para as flags classicas (systemUiVisibility), tambem
         protegidas; se tudo falhar, o video toca mesmo assim — esconder
         barra e cosmetico, nunca pre-condicao da reproducao.
       O bug da v28: este codigo rodava ANTES do setContentView e o
       getInsetsController() da janela chamava por dentro o metodo da
       DecorView, que ainda era nula neste aparelho ->
       NullPointerException -> a abertura morria no onCreate e o usuario
       via so o overlay de erro (a blindagem da v28 impediu o crash,
       mas nao salvou a abertura). */
    private void applyFullscreen() {
        try { getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); }
        catch (Throwable ignored) {}
        applyImmersive();
    }

    private void applyImmersive() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                getWindow().setDecorFitsSystemWindows(false);
                WindowInsetsController controller = getWindow().getInsetsController();
                if (controller != null) {
                    controller.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                    controller.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                    return;
                }
            } catch (Throwable ignored) {
                /* cai para as flags classicas abaixo */
            }
        }
        applyLegacyFullscreenFlags();
    }

    private void applyLegacyFullscreenFlags() {
        try {
            View decor = getWindow().getDecorView();
            if (decor == null) return;
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                        WindowManager.LayoutParams.FLAG_FULLSCREEN);
            }
            decor.setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        } catch (Throwable ignored) {}
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        /* Com o foco de volta (dialogo do sistema, retorno da
           janelinha...), as barras podem ter reaparecido: reaplica o
           modo imersivo. applyImmersive e totalmente protegido — este
           callback nunca lanca. */
        if (hasFocus) applyImmersive();
    }

    /* ------------------------------------------------------------------ */
    /* Player                                                              */
    /* ------------------------------------------------------------------ */

    /* v28: monta o ExoPlayer. Com a extensao FFmpeg em modo PREFER
       (decodifica AC3/E-AC3); se a extensao FALHAR ao carregar — classe
       ou biblioteca nativa .so indisponivel neste aparelho, o que lanca
       Exception ou ate Error (UnsatisfiedLinkError) — cai para os
       renderers PADRAO do Media3 em vez de quebrar a abertura. */
    private ExoPlayer buildPlayerWithRenderers(boolean ffmpegPrefer) {
        DefaultRenderersFactory renderersFactory = new DefaultRenderersFactory(this)
                .setExtensionRendererMode(ffmpegPrefer
                        ? DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
                        : DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF);
        return new ExoPlayer.Builder(this)
                .setRenderersFactory(renderersFactory)
                .setLoadControl(fastLoadControl())
                .build();
    }

    /* v28: abertura RAPIDA do player nosso — o video comeca com ~1,5s
       de buffer (bufferForPlaybackMs) em vez de esperar o padrao maior;
       depois de um engasgo, retoma com 3s. Os buffers de fundo seguem
       generosos (15s minimo / 40s maximo) para o ao vivo nao ficar
       travando: rapidez na ABERTURA, estabilidade na reproducao. */
    private static DefaultLoadControl fastLoadControl() {
        return new DefaultLoadControl.Builder()
                .setBufferDurationsMs(15000, 40000, 1500, 3000)
                .build();
    }

    private void buildPlayer() {
        ExoPlayer built = null;
        try { built = buildPlayerWithRenderers(true); } catch (Throwable t) { built = null; }
        if (built == null) built = buildPlayerWithRenderers(false);
        player = built;
        player.setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build(), true);
        /* v28: o wake lock de rede exige android.permission.WAKE_LOCK
           (declarada no plugin.xml desde a v28 — sem ela, o acquire() do
           WakeLockManager lancava SecurityException quando o video
           comecava a tocar e o processo morria). Mesmo com a permissao,
           a chamada fica isolada: se falhar, o video toca sem o lock
           (a tela acesa e garantida pelas flags da janela/PlayerView). */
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
                /* v30: assim que o tamanho REAL do vídeo chega, reafirma
                   o FIT — a proporção certa entra de uma vez, sem o
                   esticar-passageiro do estado inicial. */
                try { if (playerView != null) playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT); } catch (Throwable ignored) {}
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

    /* v28: qualquer falha ao montar a fonte (URL estranha, fabrica de
       midia, prepare) vira PLAYER_ERROR_EVENT com a mensagem real — o app
       mostra o erro no overlay e fecha a tela pelo fluxo normal
       (npClose -> close()). Nunca uma excecao solta no ciclo de vida. */
    private void loadFromIntent(Intent intent) {
        try {
            loadFromIntentInternal(intent);
        } catch (Throwable t) {
            emitErrorEvent("UNEXPECTED", "o player nativo nao conseguiu preparar o video: " + rootMessage(t));
        }
    }

    private void loadFromIntentInternal(Intent intent) {
        if (player == null || intent == null) return;
        String url = intent.getStringExtra(EXTRA_URL);
        if (url == null || url.length() == 0) return;
        long seekTo = intent.getLongExtra(EXTRA_SEEK_TO, 0);
        boolean autoPlay = intent.getBooleanExtra(EXTRA_AUTO_PLAY, true);
        setResizeMode(intent.getStringExtra(EXTRA_ASPECT));

        /* v30: a fonte de dados depende do ESQUEMA do endereco. Arquivo
           LOCAL (file/content — gravacao feita no app, download salvo
           no aparelho) NAO pode passar pela fabrica HTTP: o
           DefaultHttpDataSource tentava abrir o file:// como se fosse
           HTTP e o player morria com "FileURLConnection cannot be cast
           to HttpURLConnection" (log da v29) — a gravacao nunca tocava.
           Para file/content, a fabrica padrao do Media3 (arquivo local
           / ContentResolver). Para http/https, a fabrica HTTP abaixo. */
        String scheme = null;
        try { scheme = Uri.parse(url).getScheme(); } catch (Throwable ignored) {}
        boolean isHttp = scheme == null || "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme);
        DataSource.Factory dataSourceFactory;
        if (isHttp) {
            /* v28: fabrica HTTP do stream —
               - User-Agent comum de navegador (STREAM_USER_AGENT): painel
                 Xtream nao recusa por UA desconhecido;
               - setAllowCrossProtocolRedirects(true): servidores Xtream
                 respondem 302 trocando http<->https e de host; SEM isto o
                 Media3 para no redirect (o HTML5 segue) — era uma das
                 causas de "o HTML5 toca e o nativo nao";
               - timeouts curtos para a falha aparecer rapido no overlay
                 em vez de uma tela preta longa. */
            dataSourceFactory = new DefaultHttpDataSource.Factory()
                    .setUserAgent(STREAM_USER_AGENT)
                    .setAllowCrossProtocolRedirects(true)
                    .setConnectTimeoutMs(15000)
                    .setReadTimeoutMs(30000);
        } else {
            dataSourceFactory = new DefaultDataSource.Factory(this);
        }

        MediaItem.Builder itemBuilder = new MediaItem.Builder().setUri(url);
        String mime = mimeTypeFor(url);
        if (mime != null) itemBuilder.setMimeType(mime);
        MediaItem mediaItem = itemBuilder.build();

        /* Sem extensao reconhecivel na URL, mimeTypeFor devolve null e a
           DefaultMediaSourceFactory cai na fonte progressiva, que
           fareja o container pelos bytes (sniffing padrao do
           DefaultExtractorsFactory) — o video toca mesmo assim. */
        DefaultMediaSourceFactory mediaSourceFactory = new DefaultMediaSourceFactory(this)
                .setDataSourceFactory(dataSourceFactory);
        /* v28: troca de filme/canal DENTRO da mesma tela: stop() ANTES
           de trocar a fonte — libera a fonte anterior e ENCERRA a
           conexao HTTP dela. Painel Xtream costuma aceitar 1 conexao
           por usuario: abrir o stream novo com o antigo ainda aberto
           recebia recusa do servidor. */
        try { player.stop(); } catch (Throwable ignored) {}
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

    /* v30: o resize fica TRAVADO em FIT (manter a proporcao do video),
       qualquer que seja o pedido do JS: o FILL estica o video para
       encher a tela — era a "tela esticada na vertical" que o usuario
       viu 2-3 vezes em episodios antes de se corrigir sozinha. O JS da
       v30 tambem so pede FIT; esta trava e a garantia no nativo. */
    public void setResizeMode(String aspectRatio) {
        try {
            if (playerView == null) return;
            playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT);
        } catch (Throwable ignored) {}
    }

    /* ------------------------------------------------------------------ */
    /* Controles chamados pelo plugin (via PlayerSession.activity)         */
    /* ------------------------------------------------------------------ */

    /* v28: todos os controles chamados pelo plugin rodam blindados —
       uma falha num seek/troca de faixa nao pode derrubar o processo. */
    public void closeFromJs() {
        try { emitFinalAndStop(); } catch (Throwable ignored) {}
        try { finish(); } catch (Throwable ignored) {}
    }

    public void play() { try { if (player != null) player.play(); } catch (Throwable ignored) {} }
    public void pause() { try { if (player != null) player.pause(); } catch (Throwable ignored) {} }

    public void playPause() {
        try {
            if (player == null) return;
            if (player.isPlaying()) player.pause(); else player.play();
        } catch (Throwable ignored) {}
    }

    public void stopPlayback() {
        try { if (player != null) player.stop(); } catch (Throwable ignored) {}
    }

    public void seekTo(long ms) {
        try { if (player != null) player.seekTo(Math.max(0, ms)); } catch (Throwable ignored) {}
    }

    public void seekBy(long ms) {
        try { if (player != null) player.seekTo(Math.max(0, player.getCurrentPosition() + ms)); } catch (Throwable ignored) {}
    }

    public void setPlaybackSpeed(float speed) {
        try { if (player != null && speed > 0) player.setPlaybackSpeed(speed); } catch (Throwable ignored) {}
    }

    public void showController() { try { if (playerView != null) playerView.showController(); } catch (Throwable ignored) {} }
    public void hideController() { try { if (playerView != null) playerView.hideController(); } catch (Throwable ignored) {} }

    public void subTitleOff() {
        try {
            if (player == null) return;
            TrackSelectionParameters params = player.getTrackSelectionParameters().buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                    .build();
            player.setTrackSelectionParameters(params);
        } catch (Throwable ignored) {}
    }

    public void selectTrack(int trackType, int index) {
        try {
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
        } catch (Throwable ignored) {}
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

    /* v28: a razao de aspecto do PiP fica SEMPRE dentro da faixa que o
       Android aceita [0.41841, 2.39000] — fora dela o
       PictureInPictureParams lanca IllegalArgumentException. Video
       desconhecido/zero -> 16:9; video mais "em pe" que o piso -> o piso
       (100/238, um respiro acima do limite exato); mais "deitado" que o
       teto -> o teto (238/100). */
    private Rational pipAspectRatio() {
        int w = PlayerSession.videoWidth, h = PlayerSession.videoHeight;
        if (w > 0 && h > 0) {
            double r = (double) w / (double) h;
            if (r > 2.39000) return new Rational(238, 100);
            if (r < 0.41841) return new Rational(100, 238);
            return new Rational(w, h);
        }
        return new Rational(16, 9);
    }

    /** Retorna {success, message} — o MESMO formato que o app ja le.
     *  v28: NUNCA lanca — qualquer condicao errada vira uma recusa limpa
     *  com o motivo (era assim que o clique na janelinha fechava o app:
     *  o pedido chegava com a tela fora de primeiro plano ou o video
     *  ainda nao tocando e a excecao do Android nao tinha rede). */
    public JSONObject createPIPMode() {
        JSONObject response = new JSONObject();
        try {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
                response.put("success", false);
                response.put("message", "este Android nao tem janelinha (PiP exige Android 8+)");
                return response;
            }
            if (isInPip()) {
                response.put("success", true);
                response.put("message", "PIP mode is active");
                return response;
            }
            if (isFinishing() || !activityResumed) {
                response.put("success", false);
                response.put("message", "o player nativo nao esta em primeiro plano agora");
                return response;
            }
            if (player == null || !player.isPlaying()) {
                response.put("success", false);
                response.put("message", "o video ainda nao comecou a tocar");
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
        } catch (Throwable t) {
            try {
                response.put("success", false);
                response.put("message", "Failed to createPIPMode: " + t.getMessage());
            } catch (Throwable ignored) {}
        }
        return response;
    }

    private boolean enterPipInternal() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false;
        try {
            if (isFinishing()) return false;
            PictureInPictureParams params = new PictureInPictureParams.Builder()
                    .setAspectRatio(pipAspectRatio())
                    .build();
            return enterPictureInPictureMode(params);
        } catch (Throwable t) {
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
        } catch (Throwable ignored) {}
    }

    /* v28: mensagem da causa-raiz de um Throwable (a mais util para o
       usuario e para o log de erros do app). */
    private static String rootMessage(Throwable t) {
        Throwable root = t;
        while (root != null && root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        String m = root != null ? root.getMessage() : null;
        if (m == null || m.length() == 0) m = root != null ? root.getClass().getSimpleName() : "erro desconhecido";
        return m;
    }

    /* v28: emite um PLAYER_ERROR_EVENT fora do listener do player (ex.:
       a abertura da tela falhou) — o app trata igual ao erro de
       reproducao: logAppError + overlay com o texto real + Tentar de novo. */
    private void emitErrorEvent(String errorType, String message) {
        try {
            JSONObject o = new JSONObject();
            o.put("eventType", "PLAYER_ERROR_EVENT");
            o.put("errorType", errorType != null ? errorType : "UNEXPECTED");
            o.put("errorMessage", message != null ? message : "erro desconhecido");
            PlayerSession.emit(o);
        } catch (Throwable ignored) {}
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
