# Fork local do cordova-plugin-media3 (Will Player TV)

Fork local do pacote npm `cordova-plugin-media3@1.1.35`, mantido em
`plugins-local/cordova-plugin-media3` e referenciado pelo `package.json`
(`"cordova-plugin-media3": "file:plugins-local/cordova-plugin-media3"`).

## Motivo do fork

A versao publicada no npm provoca o fechamento do aplicativo ao tocar em
um conteudo para assistir (tela do player). O fork corrige as causas do
travamento e adiciona o modo Picture-in-Picture automatico.

## Alteracoes em relacao ao pacote 1.1.35

- `src/android/LayoutProvider.java`
  - `setupButtons`: ignora `exo_buttons` quando a view nao existe (null-check).
  - `setupBar`: ignora `exo_title`, `exo_subtitle`, `exo_image` e
    `exo_timebar` (e as views de posicao/duracao) quando nao existem
    (null-checks).
- `src/android/Player.java`
  - `createTransparentPlayer()`: verifica se a view do WebView tem um
    `FrameLayout` como pai antes do cast e so adiciona
    `backgroundLinearLayout` quando ele ainda nao tem pai (evita
    `ClassCastException` e `IllegalStateException` ao abrir o player).
  - `close()`: mesmo tratamento seguro do `FrameLayout` e da remocao da
    view; desliga o PiP automatico.
  - `setAutoEnterPip(boolean)`: novo metodo (Android 12+, API 31+);
    liga o Picture-in-Picture automatico em `createPlayer()` e desliga
    em `close()`.
- `types/index.d.ts`: definicoes TypeScript da API JavaScript do plugin
  (`www/exoplayer.js`).

## Arquivos nao incluidos

- `src/res/drawable/*.png` (icones `play`, `pause`, `rewind`,
  `fastforward`, `previous`, `next`): arquivos binarios do pacote
  original. Eles estao comentados no `plugin.xml` e nunca sao copiados
  para o projeto Android — a ausencia deles nao altera o APK.

## Base

Pacote npm `cordova-plugin-media3@1.1.35` (MIT, Copyright (c) 2017
Nedim Cholich), com as alteracoes acima.
