/*global cordova, module*/
/*
 Will Player TV — plugin nativo proprio (willplayer-native).

 Ponte JS do player nativo: expoe EXATAMENTE os mesmos metodos do antigo
 cordova-plugin-media3 (o app continua chamando window.ExoPlayer sem saber
 da troca). Quem toca o video e a PlayerActivity (Activity de tela cheia
 com Media3 ExoPlayer), nao mais um Dialog.

 Contrato de eventos do show() (callback de sucesso, persistente):
   {eventType: 'TIMEUPDATE_EVENT', position}              (a cada ~1s)
   {eventType: 'STATE_CHANGED_EVENT', playbackState, duration, position,
    playWhenReady, bufferPercentage, videoWidth, videoHeight}
   {eventType: 'TIMELINE_EVENT', periodDuration0, ...}
   {eventType: 'PLAYER_ERROR_EVENT', errorType, errorMessage}
   {eventType: 'STOP_EVENT', position, duration}          (a tela fechou:
    Voltar do usuario ou close() — o app salva o "continuar assistindo")
*/
module.exports = {
    show: function (parameters, successCallback, errorCallback) {
        cordova.exec(successCallback, errorCallback, "ExoPlayer", "show", [parameters]);
    },
    setStream: function (url, controller, successCallback, errorCallback) {
        cordova.exec(successCallback, errorCallback, "ExoPlayer", "setStream", [url, controller]);
    },
    playPause: function (successCallback, errorCallback) {
        cordova.exec(successCallback, errorCallback, "ExoPlayer", "playPause", []);
    },
    stop: function (successCallback, errorCallback) {
        cordova.exec(successCallback, errorCallback, "ExoPlayer", "stop", []);
    },
    seekTo: function (milliseconds, successCallback, errorCallback) {
        cordova.exec(successCallback, errorCallback, "ExoPlayer", "seekTo", [milliseconds]);
    },
    seekBy: function (milliseconds, successCallback, errorCallback) {
        cordova.exec(successCallback, errorCallback, "ExoPlayer", "seekBy", [milliseconds]);
    },
    getState: function (successCallback, errorCallback) {
        cordova.exec(successCallback, errorCallback, "ExoPlayer", "getState", []);
    },
    showController: function (successCallback, errorCallback) {
        cordova.exec(successCallback, errorCallback, "ExoPlayer", "showController", []);
    },
    hideController: function (successCallback, errorCallback) {
        cordova.exec(successCallback, errorCallback, "ExoPlayer", "hideController", []);
    },
    setController: function (controller, successCallback, errorCallback) {
        cordova.exec(successCallback, errorCallback, "ExoPlayer", "setController", [controller]);
    },
    close: function (successCallback, errorCallback) {
        cordova.exec(successCallback, errorCallback, "ExoPlayer", "close", []);
    },
    setZIndex: function (zIndex, successCallback, errorCallback) {
        cordova.exec(successCallback, errorCallback, "ExoPlayer", "setZIndex", [zIndex]);
    },
    play: function (successCallback, errorCallback) {
        cordova.exec(successCallback, errorCallback, "ExoPlayer", "play", []);
    },
    pause: function (successCallback, errorCallback) {
        cordova.exec(successCallback, errorCallback, "ExoPlayer", "pause", []);
    },
    subTitleOff: function (successCallback, errorCallback) {
        cordova.exec(successCallback, errorCallback, "ExoPlayer", "subTitleOff", []);
    },
    setSubtitleTrack: function (index, successCallback, errorCallback) {
        cordova.exec(successCallback, errorCallback, "ExoPlayer", "setSubtitleTrack", [index]);
    },
    setAudioTrack: function (index, successCallback, errorCallback) {
        cordova.exec(successCallback, errorCallback, "ExoPlayer", "setAudioTrack", [index]);
    },
    setSubtitleStyle: function (subtitle_color, subtitle_background, edgeColor, edgeType, successCallback, errorCallback) {
        cordova.exec(successCallback, errorCallback, "ExoPlayer", "setSubtitleStyle", [subtitle_color, subtitle_background, edgeColor, edgeType]);
    },
    setAspectRatio: function (aspectRatio, successCallback, errorCallback) {
        cordova.exec(successCallback, errorCallback, "ExoPlayer", "setAspectRatio", [aspectRatio]);
    },
    isPipModeSupported: function (successCallback, errorCallback) {
        cordova.exec(successCallback, errorCallback, "ExoPlayer", "isPipModeSupported", []);
    },
    createPIPMode: function (successCallback, errorCallback) {
        cordova.exec(successCallback, errorCallback, "ExoPlayer", "createPIPMode", []);
    },
    isPipMode: function (successCallback, errorCallback) {
        cordova.exec(successCallback, errorCallback, "ExoPlayer", "isPipMode", []);
    },
    getDuration: function (successCallback, errorCallback) {
        cordova.exec(successCallback, errorCallback, "ExoPlayer", "getDuration", []);
    },
    getCurrentPosition: function (successCallback, errorCallback) {
        cordova.exec(successCallback, errorCallback, "ExoPlayer", "getCurrentPosition", []);
    },
    setPlaybackSpeed: function (speed, successCallback, errorCallback) {
        cordova.exec(successCallback, errorCallback, "ExoPlayer", "setPlaybackSpeed", [speed]);
    },
    /* Abre a URL num player externo (VLC, MX Player...) via Intent
       ACTION_VIEW no Java, com try/catch de ActivityNotFoundException —
       sucesso = o player abriu; erro = nenhum player externo instalado
       (o JS avisa e o app NAO fecha). Mesmo comportamento da v26. */
    openExternal: function (url, successCallback, errorCallback) {
        cordova.exec(successCallback, errorCallback, "ExoPlayer", "openExternal", [url]);
    },
    /* v31: PLAYER EMBUTIDO (mini player) — uma PlayerView do MESMO
       ExoPlayer (NativePlayerCore) sobreposta a WebView dentro da
       MainActivity, no retangulo (dp) que o JS passa. O canal de
       eventos e o MESMO do show() (o callback de sucesso persistente
       recebe TIMEUPDATE/STATE/ERROR/STOP + os eventos novos
       MODE_EVENT e INLINE_TAP_EVENT):
         showInline(params)  — params = os do show() + rect {x,y,width,
                               height} + returnToInline (o Voltar da
                               tela cheia devolve a sessao para a view
                               pequena, sem reconectar);
         setInlineRect(rect) — move/redimensiona a view (rolagem);
         hideInline()        — some com a view (a sessao continua);
         toFullscreen()      — promove a MESMA sessao para a
                               PlayerActivity, sem recarregar o stream. */
    showInline: function (parameters, successCallback, errorCallback) {
        cordova.exec(successCallback, errorCallback, "ExoPlayer", "showInline", [parameters]);
    },
    /* v34: attach PREGUICOSO (lazy) da sessao de tela cheia no player
       pequeno. Chamado pelo app SOMENTE no momento do Voltar (a
       PlayerActivity consulta o app via MODE_EVENT 'back' antes de
       fechar): o plugin confere que e a MESMA sessao viva (regra da
       v31: player nao-IDLE, URL igual), registra o anexador NA HORA e
       fecha a tela em modo detach — a sessao continua no pequeno SEM
       nenhuma carga nova. Erro = a sessao nao e a mesma (o app cai no
       close() de sempre). Na abertura, nada disto existe: o show() de
       tela cheia nao registra anexador nenhum (a ancora pre-registrada
       da v32 foi abolida). */
    attachInline: function (parameters, successCallback, errorCallback) {
        cordova.exec(successCallback, errorCallback, "ExoPlayer", "attachInline", [parameters]);
    },
    setInlineRect: function (rect, successCallback, errorCallback) {
        cordova.exec(successCallback, errorCallback, "ExoPlayer", "setInlineRect", [rect]);
    },
    hideInline: function (successCallback, errorCallback) {
        cordova.exec(successCallback, errorCallback, "ExoPlayer", "hideInline", []);
    },
    toFullscreen: function (successCallback, errorCallback) {
        cordova.exec(successCallback, errorCallback, "ExoPlayer", "toFullscreen", []);
    }
};
