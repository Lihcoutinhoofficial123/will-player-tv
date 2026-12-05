# Cordova Media3 exoplayer Plugin

Cordova media3 exoplayer plugin.

this plugin was imported and adjusted to media3 Exoplayer based on the plugin of cordova-plugin-exoplayer https://codeclimate.com/github/frontyard/cordova-plugin-exoplayer

## Using

Create a new Cordova Project

    $ cordova create hello com.example.helloapp Hello

Install the plugin

    $ cd hello
    $ cordova plugin add cordova-plugin-exoplayer

Edit `www/js/index.js` and add the following code inside `onDeviceReady`

```js
    var successCallback = function(json) {
    };

    var errorCallback = function(error) {
    };

    var params = {
        url: "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerJoyrides.mp4",
        // optional parameters
        aspectRatio: 'FILL_SCREEN', // or FIT_SCREEN
        autoPlay: true, // default true
        seekTo: 10000, // default 0, in milliseconds
        hideTimeout: 5000, // default 5000, in milliseconds
        // showController: true, // default true
        // controller: {},
        // actionBar: false, // default false
        // inlineView: true, // default true
        // audioOnly: false, // default false
        // userAgent: "MyUserAgent", // default "ExoPlayerPlugin"
        // forwardTimeMs: 10000, // default 10000, in milliseconds
        // rewindTimeMs: 10000, // default 10000, in milliseconds
        // showBuffering: true, // default true
        // connectTimeout: 8000, // default 8000, in milliseconds
        // readTimeout: 8000, // default 8000, in milliseconds
        // dimensions: { width: 640, height: 480 }, // default fullscreen
        // streamType: "VIDEO", // default "VIDEO", or "AUDIO"
        // streamTitle: "My Stream", // default ""
        // streamDescription: "My Stream Description", // default ""
        // streamImage: "https://example.com/image.png", // default ""
        // controller: {
        //     hideTimeout: 5000,
        //     hideOnTouch: true,
        //     autoShow: true,
        //     showTimeout: 5000,
        //     streamTitle: true,
        //     streamImage: true,
        //     streamDescription: true,
        //     hideProgress: false,
        //     hideControls: false,
        //     backButton: false,
        //     immersiveMode: true,
        //     fullscreenPlayer: true
        // }
    };

    window.ExoPlayer.show(params, successCallback, errorCallback);
```

### Params

- `url` : The url of the video/audio stream. Required.
- `aspectRatio` : `FILL_SCREEN` or `FIT_SCREEN`. Default `FIT_SCREEN`.
- `autoPlay` : `true` or `false`. Default `true`.
- `seekTo` : The position in milliseconds to seek to. Default `0`.
- `hideTimeout` : The timeout in milliseconds to hide the controller. Default `5000`.
- `showController` : `true` or `false`. Default `true`.
- `controller` : An object with the controller options. See below.
- `actionBar` : `true` or `false`. Default `false`.
- `inlineView` : `true` or `false`. Default `true`.
- `audioOnly` : `true` or `false`. Default `false`.
- `userAgent` : The user agent to use for the stream. Default `"ExoPlayerPlugin"`.
- `forwardTimeMs` : The forward time in milliseconds. Default `10000`.
- `rewindTimeMs` : The rewind time in milliseconds. Default `10000`.
- `showBuffering` : `true` or `false`. Default `true`.
- `connectTimeout` : The connect timeout in milliseconds. Default `8000`.
- `readTimeout` : The read timeout in milliseconds. Default `8000`.
- `dimensions` : An object with `width` and `height`. Default fullscreen.
- `streamType` : `VIDEO` or `AUDIO`. Default `VIDEO`.
- `streamTitle` : The title of the stream. Default `""`.
- `streamDescription` : The description of the stream. Default `""`.
- `streamImage` : The image url of the stream. Default `""`.

### Controller params

- `hideTimeout` : The timeout in milliseconds to hide the controller. Default `5000`.
- `hideOnTouch` : `true` or `false`. Default `true`.
- `autoShow` : `true` or `false`. Default `true`.
- `showTimeout` : The timeout in milliseconds to show the controller. Default `5000`.
- `streamTitle` : `true` or `false`. Default `true`.
- `streamImage` : `true` or `false`. Default `true`.
- `streamDescription` : `true` or `false`. Default `true`.
- `hideProgress` : `true` or `false`. Default `false`.
- `hideControls` : `true` or `false`. Default `false`.
- `backButton` : `true` or `false`. Default `false`.
- `immersiveMode` : `true` or `false`. Default `true`.
- `fullscreenPlayer` : `true` or `false`. Default `true`.

### Methods

```js
    window.ExoPlayer.show(params, successCallback, errorCallback);
    window.ExoPlayer.setStream(params, successCallback, errorCallback);
    window.ExoPlayer.playPause(successCallback, errorCallback);
    window.ExoPlayer.stop(successCallback, errorCallback);
    window.ExoPlayer.seekTo(milliseconds, successCallback, errorCallback);
    window.ExoPlayer.seekBy(milliseconds, successCallback, errorCallback);
    window.ExoPlayer.getState(successCallback, errorCallback);
    window.ExoPlayer.showController(successCallback, errorCallback);
    window.ExoPlayer.hideController(successCallback, errorCallback);
    window.ExoPlayer.setController(controller, successCallback, errorCallback);
    window.ExoPlayer.close(successCallback, errorCallback);
    window.ExoPlayer.setZIndex(zIndex, successCallback, errorCallback);
    window.ExoPlayer.play(successCallback, errorCallback);
    window.ExoPlayer.pause(successCallback, errorCallback);
    window.ExoPlayer.setSubtitleTrack(trackId, successCallback, errorCallback);
    window.ExoPlayer.setAudioTrack(trackId, successCallback, errorCallback);
    window.ExoPlayer.subTitleOff(successCallback, errorCallback);
    window.ExoPlayer.setSubtitleStyle(style, successCallback, errorCallback);
    window.ExoPlayer.setAspectRatio(aspectRatio, successCallback, errorCallback);
    window.ExoPlayer.createPIPMode(successCallback, errorCallback);
    window.ExoPlayer.isPipModeSupported(successCallback, errorCallback);
    window.ExoPlayer.isPipMode(successCallback, errorCallback);
```

### Events

```js
    // Event types: onStart, onStop, onPause, onResume, onBuffering, onReady, onEnded, onError, onStateChanged, onPositionDiscontinuity, onSeek, onTimelineChanged, onAudioFocus, onTracksChanged, onTimeUpdate, onLoadingChanged
    var successCallback = function(json) {
        // json.eventType
        // json.position
        // json.duration
        // json.state
        // json.tracks
    };
```

## Supported Platforms

- Android

## License

MIT
