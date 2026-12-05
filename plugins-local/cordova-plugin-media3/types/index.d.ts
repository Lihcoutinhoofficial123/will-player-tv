// TypeScript definitions for the local fork of cordova-plugin-media3 (v20).
// Based on the plugin's www/exoplayer.js API (cordova-plugin-media3@1.1.35).
// Note: the npm package 1.1.35 does not ship a types/ directory; this file
// was written from the plugin's JavaScript API. It is inert for the build
// (Cordova and Gradle ignore it).

export interface ExoPlayerController {
  streamImage?: string;
  streamTitle?: string;
  streamDescription?: string;
  hideProgress?: boolean;
  hidePosition?: boolean;
  hideDuration?: boolean;
  controlIcons?: { [key: string]: string | null };
  textColor?: string;
  buttonsColor?: string;
  bufferingColor?: string;
}

export interface ExoPlayerParameters {
  url: string;
  userAgent?: string;
  aspectRatio?: string;
  hideTimeout?: number;
  autoPlay?: boolean;
  seekTo?: number;
  forwardTime?: number;
  rewindTime?: number;
  audioOnly?: boolean;
  subtitleUrl?: string;
  connectTimeout?: number;
  readTimeout?: number;
  retryCount?: number;
  showBuffering?: boolean;
  controller?: ExoPlayerController;
  inlineView?: boolean;
  dimensions?: { width?: number; height?: number };
}

export interface ExoPlayer {
  show(parameters: ExoPlayerParameters, successCallback?: (result: any) => void, errorCallback?: (error: any) => void): void;
  setStream(url: string, controller: ExoPlayerController, successCallback?: (result: any) => void, errorCallback?: (error: any) => void): void;
  playPause(successCallback?: (result: any) => void, errorCallback?: (error: any) => void): void;
  stop(successCallback?: (result: any) => void, errorCallback?: (error: any) => void): void;
  seekTo(milliseconds: number, successCallback?: (result: any) => void, errorCallback?: (error: any) => void): void;
  seekBy(milliseconds: number, successCallback?: (result: any) => void, errorCallback?: (error: any) => void): void;
  getState(successCallback?: (result: any) => void, errorCallback?: (error: any) => void): void;
  showController(successCallback?: (result: any) => void, errorCallback?: (error: any) => void): void;
  hideController(successCallback?: (result: any) => void, errorCallback?: (error: any) => void): void;
  setController(controller: ExoPlayerController, successCallback?: (result: any) => void, errorCallback?: (error: any) => void): void;
  close(successCallback?: (result: any) => void, errorCallback?: (error: any) => void): void;
  setZIndex(zIndex: number, successCallback?: (result: any) => void, errorCallback?: (error: any) => void): void;
  play(successCallback?: (result: any) => void, errorCallback?: (error: any) => void): void;
  pause(successCallback?: (result: any) => void, errorCallback?: (error: any) => void): void;
  subTitleOff(successCallback?: (result: any) => void, errorCallback?: (error: any) => void): void;
  setSubtitleTrack(index: number, successCallback?: (result: any) => void, errorCallback?: (error: any) => void): void;
  setAudioTrack(index: number, successCallback?: (result: any) => void, errorCallback?: (error: any) => void): void;
  setSubtitleStyle(subtitle_color: string, subtitle_background: string, edgeColor: string, edgeType: number, successCallback?: (result: any) => void, errorCallback?: (error: any) => void): void;
  setAspectRatio(aspectRatio: string, successCallback?: (result: any) => void, errorCallback?: (error: any) => void): void;
  isPipModeSupported(successCallback?: (result: any) => void, errorCallback?: (error: any) => void): void;
  createPIPMode(successCallback?: (result: any) => void, errorCallback?: (error: any) => void): void;
  isPipMode(successCallback?: (result: any) => void, errorCallback?: (error: any) => void): void;
  getDuration(successCallback?: (result: any) => void, errorCallback?: (error: any) => void): void;
  getCurrentPosition(successCallback?: (result: any) => void, errorCallback?: (error: any) => void): void;
}

declare global {
  interface Window {
    ExoPlayer: ExoPlayer;
  }
}
