# cordova-plugin-media3 — fork Will Player TV (v20)

Fork local do `cordova-plugin-media3@1.1.35` (Media3 1.8.0). Motivo: a v19
fechava o aplicativo toda vez que tentava assistir qualquer coisa — um crash
nativo no plugin não pode ser pego por try/catch em JS, ele mata o app.

## Fork v21 (2026-12-05) — plugin.xml alinhado
- `plugin.xml`: `id` alterado de `cordova-plugin-exoplayer-tv` (2.6.0, como o
  pacote npm publica) para **`cordova-plugin-media3`** e `version` para
  **`1.1.35-willplayer1`** — o MESMO nome/versão do `package.json` do fork, do
  `config.xml` e do `package.json` do app. Antes o nome de instalação
  (cordova-plugin-media3) divergia do id interno do plugin.xml, o que podia
  impedir o Cordova de registrar o js-module. O nome do módulo JS
  (`ExoPlayer`, clobbers `ExoPlayer`), o pacote Java e o feature name
  continuam EXATAMENTE os mesmos. Verificado com `cordova platform add
  android` local: o módulo entra no `cordova_plugins.js` gerado com o
  clobber `ExoPlayer`.

## O que foi corrigido (só null-checks e defesas — nenhuma função mudou)

`src/android/LayoutProvider.java`
- `setupButtons` (ramo sem `controlIcons`): `exoButtons.setVisibility(GONE)`
  sem checar se `findView` retornou null → NullPointerException. Agora checa.
- `setupBar`: `titleView.setText(streamTitle)` e
  `subtitleView.setText(streamDescription)` sem null-check — o app passa
  título e descrição sempre, então era o crash mais provável ao abrir
  qualquer vídeo. Agora checa `titleView`, `subtitleView`, `imageView` e
  `timebarView` antes de usar. `findView(timebarView, ...)` para posição e
  duração só roda quando o timebar existe (antes dava NPE se ele fosse null).

`src/android/Player.java`
- `createTransparentPlayer`: cast do pai da WebView para `FrameLayout` sem
  checar (ClassCastException) + `addView` sem checar se a view já tinha pai
  (IllegalStateException). Agora checa `instanceof FrameLayout` e
  `getParent() == null`, e qualquer falha vira só um log.
- `close()`: mesmo cast sem checar no início + `removeView` sem checar o
  wrapper nulo; `backgroundLinearLayout` nunca era zerado. Agora checa tudo
  e zera o campo depois de remover.
- `setAutoEnterPip(boolean)` (novo): a partir do Android 12 (API 31),
  `PictureInPictureParams.setAutoEnterEnabled(true)` faz o sistema colocar a
  atividade na janelinha SOZINHO quando o usuário aperta Home / troca de
  app. Ligado no `createPlayer()` e desligado no `close()`, para a
  janelinha só aparecer enquanto há vídeo tocando. O `createPIPMode()`
  original (entrada manual) continua como está. Precisa de
  `android:supportsPictureInPicture="true"` na MainActivity (config.xml).

O `plugin.xml` não foi alterado (continua Media3 1.8.0, sem mediarouter).
A chamada JS também foi endurecida no app: o `controller` do `show()` agora
passa `controlIcons: {}` (cai no ramo do `setupButtons` que checa cada botão).

## Como voltar para o npm
Em `config.xml` e `package.json`, troque o spec de volta para `1.1.35`.
