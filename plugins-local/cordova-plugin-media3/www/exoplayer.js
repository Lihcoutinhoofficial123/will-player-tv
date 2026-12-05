/*
 The MIT License (MIT)
 Copyright (c) 2017 Nedim Cholich

 Permission is hereby granted, free of charge, to any person obtaining a copy
 of this software and associated documentation files (the "Software"), to deal
 in the Software without restriction, including without limitation the rights
 to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 copies of the Software, and to permit persons to whom the Software is
 furnished to do so, subject to the following conditions:

 The above copyright notice and this permission notice shall be included in all
 copies or substantial portions of the Software.

 THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 SOFTWARE.
*/

var exec = require('cordova/exec');

function ExoPlayer() {
    this._events = {};
}

ExoPlayer.prototype.show = function(params, success, error) {
    if (typeof params === 'function') {
        error = success;
        success = params;
        params = {};
    }
    exec(success, error, 'ExoPlayer', 'show', [params]);
};

ExoPlayer.prototype.setStream = function(params, success, error) {
    if (typeof params === 'function') {
        error = success;
        success = params;
        params = {};
    }
    exec(success, error, 'ExoPlayer', 'setStream', [params]);
};

ExoPlayer.prototype.playPause = function(success, error) {
    exec(success, error, 'ExoPlayer', 'playPause', []);
};

ExoPlayer.prototype.stop = function(success, error) {
    exec(success, error, 'ExoPlayer', 'stop', []);
};

ExoPlayer.prototype.seekTo = function(milliseconds, success, error) {
    exec(success, error, 'ExoPlayer', 'seekTo', [milliseconds]);
};

ExoPlayer.prototype.seekBy = function(milliseconds, success, error) {
    exec(success, error, 'ExoPlayer', 'seekBy', [milliseconds]);
};

ExoPlayer.prototype.getState = function(success, error) {
    exec(success, error, 'ExoPlayer', 'getState', []);
};

ExoPlayer.prototype.showController = function(success, error) {
    exec(success, error, 'ExoPlayer', 'showController', []);
};

ExoPlayer.prototype.hideController = function(success, error) {
    exec(success, error, 'ExoPlayer', 'hideController', []);
};

ExoPlayer.prototype.setController = function(controller, success, error) {
    exec(success, error, 'ExoPlayer', 'setController', [controller]);
};

ExoPlayer.prototype.close = function(success, error) {
    exec(success, error, 'ExoPlayer', 'close', []);
};

ExoPlayer.prototype.setZIndex = function(zIndex, success, error) {
    exec(success, error, 'ExoPlayer', 'setZIndex', [zIndex]);
};

ExoPlayer.prototype.play = function(success, error) {
    exec(success, error, 'ExoPlayer', 'play', []);
};

ExoPlayer.prototype.pause = function(success, error) {
    exec(success, error, 'ExoPlayer', 'pause', []);
};

ExoPlayer.prototype.setSubtitleTrack = function(trackId, success, error) {
    exec(success, error, 'ExoPlayer', 'setSubtitleTrack', [trackId]);
};

ExoPlayer.prototype.setAudioTrack = function(trackId, success, error) {
    exec(success, error, 'ExoPlayer', 'setAudioTrack', [trackId]);
};

ExoPlayer.prototype.subTitleOff = function(success, error) {
    exec(success, error, 'ExoPlayer', 'subTitleOff', []);
};

ExoPlayer.prototype.setSubtitleStyle = function(style, success, error) {
    exec(success, error, 'ExoPlayer', 'setSubtitleStyle', [style]);
};

ExoPlayer.prototype.setAspectRatio = function(aspectRatio, success, error) {
    exec(success, error, 'ExoPlayer', 'setAspectRatio', [aspectRatio]);
};

ExoPlayer.prototype.createPIPMode = function(success, error) {
    exec(success, error, 'ExoPlayer', 'createPIPMode', []);
};

ExoPlayer.prototype.isPipModeSupported = function(success, error) {
    exec(success, error, 'ExoPlayer', 'isPipModeSupported', []);
};

ExoPlayer.prototype.isPipMode = function(success, error) {
    exec(success, error, 'ExoPlayer', 'isPipMode', []);
};

module.exports = new ExoPlayer();
