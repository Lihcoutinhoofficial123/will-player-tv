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

import androidx.media3.common.C;
import androidx.media3.common.Player;
import androidx.media3.common.TrackSelectionOverride;
import androidx.media3.common.TrackSelectionParameters;
import androidx.media3.common.Tracks;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.PlayerView;

import org.json.JSONObject;

/**
 * A tela cheia do player nativo: uma Activity de verdade, por cima do
 * app, com um PlayerView anexado ao ExoPlayer COMPARTILHADO
 * (NativePlayerCore).
 *
 * Até a v30 o player nascia e morria nesta Activity. Na v31 ele vive
 * no NativePlayerCore: esta tela só anexa a própria view quando abre e
 * desanexa quando fecha. Com a sessão ancorada no player pequeno
 * (returnToInline), o Voltar NÃO encerra a sessão: a Activity fecha em
 * modo "detach" (sem STOP_EVENT, sem liberar o player), o plugin anexa
 * a view embutida na MainActivity e a MESMA sessão segue tocando lá —
 * sem conexão nova com o servidor. Sem âncora, o comportamento é o de
 * sempre: Voltar/close() encerra, emite o STOP_EVENT e libera o player.
 *
 * v34: a âncora NÃO nasce mais na abertura. Sessão nascida na tela
 * cheia abre sem anexador e sem estado ancorado (como a v31); no
 * Voltar, esta tela CONSULTA o JS (MODE_EVENT 'back') e a âncora, se
 * houver caixa de mini atrás, nasce naquela hora via ação
 * attachInline do plugin (detachToInlineNow) — o recurso é o mesmo
 * para o usuário, mas durante a reprodução nada do mundo inline
 * existe ou age sobre o player (ver handleBackPressed).
 *
 * v36: a consulta do Voltar NUNCA disparava no aparelho (log da v35:
 * toda sessão nascida em show() terminava em "tela fechada" sem uma
 * linha da consulta). A causa é o PRIMEIRO elo: o app roda com
 * targetSdk 36 e, no Android 15+, o Voltar preditivo é o padrão para
 * target 35+ — o sistema NÃO chama mais o onBackPressed() legado
 * (nem entrega KEYCODE_BACK à Activity); sem um OnBackInvokedCallback
 * registrado, o callback padrão do sistema simplesmente FECHA a
 * Activity, e o STOP_EVENT que o JS via era o do onDestroy nesse
 * fechamento seco. Os três ramos do Voltar (PiP, detach de quem
 * nasceu no mini, consulta de quem nasceu na cheia) viviam dentro do
 * onBackPressed — mortos. A lógica agora mora em handleBackPressed()
 * e é registrada TAMBÉM no OnBackInvokedDispatcher (API 33+): onde o
 * preditivo está ativo, dispara o callback; nos demais aparelhos
 * (Android 13/14 sem opt-in, onde o callback registrado nem é
 * despachado), dispara o onBackPressed() legado. Exatamente um
 * caminho por aparelho, a mesma decisão. A MainActivity do Cordova
 * nunca sofreu disso por ser AppCompat/ComponentActivity (o
 * dispatcher novo é roteado ao tratamento legado) — era por isso que
 * o Voltar DENTRO do app sempre funcionou no mesmo aparelho.
 *
 * Blindagens herdadas (v28/v29): nenhuma falha de runtime no caminho
 * de abertura pode matar o processo — qualquer Throwable vira um
 * PLAYER_ERROR_EVENT com a mensagem real e a tela fecha limpa; o modo
 * imersivo roda DEPOIS do setContentView e é protegido por dentro.
 */
public class PlayerActivity extends Activity {

    public static final String EXTRA_URL = "wp_url";
    public static final String EXTRA_USER_AGENT = "wp_user_agent";
    public static final String EXTRA_SEEK_TO = "wp_seek_to";
    public static final String EXTRA_AUTO_PLAY = "wp_auto_play";
    public static final String EXTRA_TITLE = "wp_title";
    public static final String EXTRA_ASPECT = "wp_aspect";
    /* v31: abrir SÓ para exibir a sessão que já existe (veio do player
       pequeno) — anexa a view, sem recarregar o stream. */
    public static final String EXTRA_ATTACH_ONLY = "wp_attach_only";

    private PlayerView playerView;
    private boolean stopSent = false;
    /* v34: o Voltar de uma sessao que NASCEU na tela cheia nao decide
       mais nada sozinho: a Activity avisa o JS (MODE_EVENT 'back') e
       espera a decisao dele por esta janela curta — attach preguicoso
       (detachToInlineNow, chamado pelo plugin) ou close() de verdade.
       Se ninguem responder na janela, fecha de verdade. A flag so
       existe durante a consulta: durante a reproducao, NADA de
       estado ancorado/inline vive nesta tela (a ancora pre-registrada
       da v32 foi abolida — ver WillNativePlugin.handleShow). */
    private boolean backDecisionPending = false;
    private static final long BACK_DECISION_GRACE_MS = 700;
    /* v36: o OnBackInvokedCallback registrado no onCreate (API 33+).
       Guardado como Object de propósito: o tipo android.window.*
       nem existe abaixo da API 33 e o campo não pode forçar a
       resolução dele em aparelho antigo — quem toca no valor real
       vive só dentro dos trechos protegidos por SDK_INT >= 33. */
    private Object backInvokedCallback;
    /* A Activity está retomada/em primeiro plano? O PiP só pode ser
       pedido nesse estado — fora dele o Android lança
       IllegalStateException. */
    private boolean activityResumed = false;

    /* ------------------------------------------------------------------ */
    /* Ciclo de vida                                                       */
    /* ------------------------------------------------------------------ */

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        PlayerSession.activity = this;
        registerBackCallback();
        try {
            playerView = new PlayerView(this);
            playerView.setUseController(true);
            playerView.setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING);
            playerView.setKeepScreenOn(true);
            playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT);
            setContentView(playerView);

            /* O modo imersivo roda DEPOIS do setContentView — antes ele
               batia na DecorView ainda nula neste aparelho (NPE da v28)
               e abortava a abertura inteira. */
            applyFullscreen();

            attachPlayer();
            Intent intent = getIntent();
            boolean attachOnly = intent != null && intent.getBooleanExtra(EXTRA_ATTACH_ONLY, false);
            if (!attachOnly) {
                loadFromIntent(intent);
            } else {
                /* Veio do player pequeno: a sessão já está tocando —
                   só garante o retrato fresco para o JS. */
                NativePlayerCore.updateSnapshot();
            }
            NativePlayerCore.startTimeUpdates();
        } catch (Throwable t) {
            NativePlayerCore.emitErrorEvent("UNEXPECTED", "o player nativo nao conseguiu abrir: " + NativePlayerCore.rootMessage(t));
            try { finish(); } catch (Throwable ignored) {}
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        try {
            setIntent(intent);
            boolean attachOnly = intent != null && intent.getBooleanExtra(EXTRA_ATTACH_ONLY, false);
            if (!attachOnly) {
                stopSent = false;
                loadFromIntent(intent);
            } else {
                NativePlayerCore.updateSnapshot();
            }
        } catch (Throwable t) {
            NativePlayerCore.emitErrorEvent("UNEXPECTED", "o player nativo nao conseguiu trocar o video: " + NativePlayerCore.rootMessage(t));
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

    /* v36: registra a lógica do Voltar no OnBackInvokedDispatcher
       (API 33+). É ESTE registro que devolve o Voltar à vida nos
       aparelhos com o gesto preditivo ativo (Android 15+ com target
       35+: o onBackPressed() legado não é mais chamado e, sem
       callback, o sistema fecha a Activity por conta própria — foi o
       que matou a consulta do Voltar e o detach pós-PiP no log da
       v35). Abaixo da API 33 (ou onde o preditivo não está ativo), o
       callback registrado simplesmente nunca é despachado e quem
       vale é o onBackPressed() — os dois chamam handleBackPressed(),
       então a decisão é uma só. */
    private void registerBackCallback() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return;
        try {
            android.window.OnBackInvokedCallback cb = new android.window.OnBackInvokedCallback() {
                @Override public void onBackInvoked() { handleBackPressed(); }
            };
            backInvokedCallback = cb;
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, cb);
        } catch (Throwable ignored) {
            /* sem o registro, o onBackPressed() legado segue valendo
               nos aparelhos em que o sistema ainda o chama */
        }
    }

    @Override
    public void onBackPressed() {
        handleBackPressed();
    }

    /* A lógica do Voltar em si — UMA só, chamada pelo onBackPressed()
       legado e pelo OnBackInvokedCallback (v36). Exatamente um dos
       dois dispara por aparelho. */
    private void handleBackPressed() {
        /* Na janelinha (PiP), o Voltar encerra como sempre, sem
           consulta — comportamento herdado, intocado. */
        if (isInPip()) {
            try { emitFinalAndStop(); } catch (Throwable ignored) {}
            try { finish(); } catch (Throwable ignored) {}
            return;
        }
        /* Sessao que NASCEU no player pequeno (a ancora original da
           v31, criada pelo showInline/toFullscreen): o Voltar devolve
           a sessao para a view embutida direto (detach: sem STOP, sem
           liberar o player) — caminho da v31, intocado. */
        if (PlayerSession.returnToInline) {
            PlayerSession.detachToInline = true;
            try { finish(); } catch (Throwable ignored) {}
            return;
        }
        /* v34: sessao que nasceu na TELA CHEIA — o Voltar consulta o
           JS ANTES de fechar. Na abertura NAO foi registrado anexador
           nenhum nem estado ancorado (a ancora da v32 nascia no show()
           e todo stream passou a morrer com 403 aos ~4s; a da v34 e
           PREGUICOSA). Quem conhece o contexto da tela atras e o JS:
           havendo caixa de mini, ele responde chamando a acao
           attachInline do plugin (que registra o anexador NA HORA e
           chama detachToInlineNow); nao havendo, ele chama o close()
           de sempre. Sem resposta dentro da janela de graca, fecha de
           verdade aqui — o Voltar nunca fica preso. */
        if (backDecisionPending) return;
        backDecisionPending = true;
        try {
            JSONObject o = new JSONObject();
            o.put("eventType", "MODE_EVENT");
            o.put("mode", "back");
            PlayerSession.emit(o);
        } catch (Throwable ignored) {}
        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override public void run() {
                if (!backDecisionPending || isFinishing()) return;
                backDecisionPending = false;
                try { emitFinalAndStop(); } catch (Throwable ignored) {}
                try { finish(); } catch (Throwable ignored) {}
            }
        }, BACK_DECISION_GRACE_MS);
    }

    /* v34: chamado pelo plugin (acao attachInline) quando o JS decide,
       NO MOMENTO do Voltar, que a sessao continua no player pequeno.
       E o MESMO fechamento em modo detach da v31 (o onDestroy nao
       emite STOP nem libera o player; o anexador registrado pelo
       plugin pousa a view embutida sobre a sessao viva) — a unica
       diferenca e QUANDO a ancora nasce: so agora, nunca na abertura. */
    public void detachToInlineNow() {
        backDecisionPending = false;
        PlayerSession.detachToInline = true;
        try { finish(); } catch (Throwable ignored) {}
    }

    @Override
    protected void onDestroy() {
        backDecisionPending = false; /* v34: a consulta do Voltar morre com a tela */
        /* v36: desfaz o registro do Voltar preditivo (API 33+). */
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && backInvokedCallback != null) {
            try {
                getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(
                        (android.window.OnBackInvokedCallback) backInvokedCallback);
            } catch (Throwable ignored) {}
            backInvokedCallback = null;
        }
        /* Desanexa a NOSSA view — o player NÃO é liberado aqui quando a
           sessão continua (detach) nem quando outra view assume. */
        try {
            if (playerView != null) playerView.setPlayer(null);
            if (PlayerSession.attachedView == playerView) PlayerSession.attachedView = null;
        } catch (Throwable ignored) {}
        if (PlayerSession.detachToInline) {
            /* v31: fechamento em modo detach — a sessão segue viva no
               player compartilhado. Avisa o JS (MODE_EVENT) e roda o
               gancho do plugin, que anexa a view embutida na
               MainActivity. NENHUM STOP_EVENT sai daqui. */
            PlayerSession.detachToInline = false;
            try {
                NativePlayerCore.updateSnapshot();
                JSONObject o = new JSONObject();
                o.put("eventType", "MODE_EVENT");
                o.put("mode", "inline");
                PlayerSession.emit(o);
            } catch (Throwable ignored) {}
            Runnable attacher = PlayerSession.inlineAttacher;
            PlayerSession.inlineAttacher = null;
            if (attacher != null) {
                try { attacher.run(); } catch (Throwable ignored) {}
            }
        } else {
            /* Fechamento de verdade: STOP_EVENT (se ainda não saiu) e o
               player compartilhado é liberado — a sessão acabou. */
            try { emitFinalAndStop(); } catch (Throwable ignored) {}
            NativePlayerCore.release();
        }
        if (PlayerSession.activity == this) PlayerSession.activity = null;
        super.onDestroy();
    }

    @Override
    public void onUserLeaveHint() {
        super.onUserLeaveHint();
        // Usuário apertou Home/recents com o vídeo tocando: entra na
        // janelinha (se o aparelho/app permitir). Sem vídeo tocando, não.
        try {
            if (!isFinishing() && NativePlayerCore.isPlaying()) {
                enterPipInternal();
            }
        } catch (Throwable ignored) {}
    }

    @Override
    public void onPictureInPictureModeChanged(boolean isInPictureInPictureMode, Configuration newConfig) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig);
        // Na janelinha os controles somem (o sistema mostra os dele).
        if (playerView != null) playerView.setUseController(!isInPictureInPictureMode);
        /* v32 (item 6): avisa o JS da transicao — o log de diagnostico
           registra entrou (mode "pip") e expandiu de volta (mode
           "pip-exit"). O fechamento no X NAO passa por aqui com false:
           a Activity e destruida direto e o JS fica sabendo pelo
           STOP_EVENT (com a flag de PiP ligada, ele registra o
           fechamento da janelinha). */
        try {
            JSONObject o = new JSONObject();
            o.put("eventType", "MODE_EVENT");
            o.put("mode", isInPictureInPictureMode ? "pip" : "pip-exit");
            PlayerSession.emit(o);
        } catch (Throwable ignored) {}
    }

    /* O "chrome" da janela (tela cheia / esconder as barras do sistema)
       em camadas que NUNCA abortam a abertura do player — herdado da
       v29, sem mudança de comportamento. */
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
                /* cai para as flags clássicas abaixo */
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
        /* Com o foco de volta, as barras podem ter reaparecido: reaplica
           o modo imersivo. applyImmersive é totalmente protegido. */
        if (hasFocus) applyImmersive();
    }

    /* ------------------------------------------------------------------ */
    /* Player compartilhado                                                */
    /* ------------------------------------------------------------------ */

    /* Anexa a view desta tela ao player compartilhado (criando-o se for
       a primeira vez). A sessão — e a conexão — é a mesma que a view
       embutida usa. */
    private void attachPlayer() {
        ExoPlayer p = NativePlayerCore.ensurePlayer(this);
        playerView.setPlayer(p);
        PlayerSession.attachedView = playerView;
    }

    private void loadFromIntent(Intent intent) {
        if (intent == null) return;
        String url = intent.getStringExtra(EXTRA_URL);
        if (url == null || url.length() == 0) return;
        long seekTo = intent.getLongExtra(EXTRA_SEEK_TO, 0);
        boolean autoPlay = intent.getBooleanExtra(EXTRA_AUTO_PLAY, true);
        setResizeMode(intent.getStringExtra(EXTRA_ASPECT));
        NativePlayerCore.load(this, url, seekTo, autoPlay);
    }

    /* O resize fica TRAVADO em FIT (manter a proporção do vídeo),
       qualquer que seja o pedido do JS: o FILL estica o vídeo para
       encher a tela — era a "tela esticada na vertical" da v29/v30. */
    public void setResizeMode(String aspectRatio) {
        try {
            if (playerView == null) return;
            playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT);
        } catch (Throwable ignored) {}
    }

    /* ------------------------------------------------------------------ */
    /* Controles chamados pelo plugin (via PlayerSession.activity)         */
    /* ------------------------------------------------------------------ */

    public void closeFromJs() {
        /* Fechamento vindo do JS é SEMPRE de verdade — nunca detach. */
        backDecisionPending = false; /* v34: respondeu a consulta do Voltar — a graca nao fecha de novo */
        PlayerSession.returnToInline = false;
        PlayerSession.detachToInline = false;
        try { emitFinalAndStop(); } catch (Throwable ignored) {}
        try { finish(); } catch (Throwable ignored) {}
    }

    public void play() { NativePlayerCore.play(); }
    public void pause() { NativePlayerCore.pause(); }
    public void playPause() { NativePlayerCore.playPause(); }
    public void stopPlayback() { NativePlayerCore.stopPlayback(); }

    public void seekTo(long ms) { NativePlayerCore.seekTo(ms); }
    public void seekBy(long ms) { NativePlayerCore.seekBy(ms); }
    public void setPlaybackSpeed(float speed) { NativePlayerCore.setPlaybackSpeed(speed); }

    public void showController() { try { if (playerView != null) playerView.showController(); } catch (Throwable ignored) {} }
    public void hideController() { try { if (playerView != null) playerView.hideController(); } catch (Throwable ignored) {} }

    public void subTitleOff() {
        try {
            ExoPlayer p = NativePlayerCore.player;
            if (p == null) return;
            TrackSelectionParameters params = p.getTrackSelectionParameters().buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                    .build();
            p.setTrackSelectionParameters(params);
        } catch (Throwable ignored) {}
    }

    public void selectTrack(int trackType, int index) {
        try {
            ExoPlayer p = NativePlayerCore.player;
            if (p == null || index < 0) return;
            Tracks tracks = p.getCurrentTracks();
            int seen = -1;
            TrackSelectionParameters.Builder builder = p.getTrackSelectionParameters().buildUpon();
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
            if (seen >= index) p.setTrackSelectionParameters(builder.build());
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

    /* A razão de aspecto do PiP fica SEMPRE dentro da faixa que o
       Android aceita [0.41841, 2.39000] — fora dela o
       PictureInPictureParams lança IllegalArgumentException. */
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

    /** Retorna {success, message} — o MESMO formato que o app já lê.
     *  NUNCA lança — qualquer condição errada vira uma recusa limpa
     *  com o motivo. */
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
            if (!NativePlayerCore.isPlaying()) {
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
                response.put("message", "a janelinha esta desligada para o app: ative em Ajustes > Apps > X Pro > Picture-in-picture");
                return response;
            }
            boolean ok = enterPipInternal();
            /* v32 (item 6): entrou na janelinha por dentro do app —
               entrega a tela ao sistema (ver handScreenToSystem). */
            if (ok) handScreenToSystem();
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

    /* v32 (item 6): a causa do "tudo preto atras da janelinha".
       A PlayerActivity vive na MESMA task da MainActivity. Entrando no
       PiP pelo BOTAO do app (createPIPMode), a task do app CONTINUA em
       primeiro plano: a Activity sai para a pilha fixada e o sistema
       mostra atras dela a proxima da task — a MainActivity, cuja
       WebView esta no estado de tela cheia do player (a caixa .fs
       cobre a tela inteira, PRETA e vazia: quem toca e o player
       nativo, o <video> do HTML5 esta sem stream). Resultado: a
       janelinha flutuando sobre um fundo preto do proprio app.
       Padrao YouTube: entrou na janelinha por dentro do app, a tela e
       ENTREGUE AO SISTEMA — a tela inicial (launcher) vem para a
       frente e a janelinha flutua sobre ela (ou sobre o app que o
       usuario abrir). Tocar na janelinha/expandir traz esta Activity
       de volta em tela cheia; fechar no X destrói a Activity (o
       STOP_EVENT encerra a sessao no JS) com o launcher atras — nada
       de tela preta presa.
       Quem entra pelo onUserLeaveHint (botao Home/recentes) NAO passa
       por aqui: nesse caminho o sistema ja esta tirando a task da
       frente, e forçar a Home lutaria com a troca de app do usuario. */
    private void handScreenToSystem() {
        try {
            Intent home = new Intent(Intent.ACTION_MAIN);
            home.addCategory(Intent.CATEGORY_HOME);
            home.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(home);
        } catch (Throwable ignored) {}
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
    /* Eventos para o JS                                                   */
    /* ------------------------------------------------------------------ */

    /** TIMEUPDATE final (posição/duração exatas do fechamento) +
     *  STOP_EVENT. Sai uma única vez por abertura da tela. */
    private void emitFinalAndStop() {
        if (stopSent) return;
        stopSent = true;
        NativePlayerCore.updateSnapshot();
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
