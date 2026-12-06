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
package ma.naja7host.cordova.plugin.exoplayer;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Color;
import android.net.*;
import android.view.ViewGroup;
import org.apache.cordova.*;
import org.json.*;

public class Plugin extends CordovaPlugin {
    private Player player;

    @Override
    public boolean execute(final String action, final JSONArray data, final CallbackContext callbackContext) throws JSONException {
        try {
            final Plugin self = this;
            if (action.equals("show")) {
                cordova.getActivity().runOnUiThread(new Runnable() {
                    public void run() {
                        if (self.player != null) {
                            self.player.close();
                        }
                        JSONObject params = data.optJSONObject(0);
                        self.player = new Player(new Configuration(params), cordova.getActivity(), callbackContext, webView);
                        webView.getView().setBackgroundColor(Color.TRANSPARENT);
                        self.player.createPlayer();
                        new CallbackResponse(callbackContext).send(PluginResult.Status.NO_RESULT, true);
                    }
                });
                return true;
            }
            else if (action.equals("setStream")) {
                if (self.player == null) {
                    return false;
                }
                final String url = data.optString(0, null);
                final JSONObject controller = data.optJSONObject(1);
                cordova.getActivity().runOnUiThread(new Runnable() {
                    public void run() {
                        self.player.setStream(Uri.parse(url), controller);
                        new CallbackResponse(callbackContext).send(PluginResult.Status.NO_RESULT, true);
                    }
                });
                return true;
            }
            else if (action.equals("playPause")) {
                if (self.player == null) {
                    return false;
                }
                cordova.getActivity().runOnUiThread(new Runnable() {
                    public void run() {
                        self.player.playPause();
                        new CallbackResponse(callbackContext).send(PluginResult.Status.NO_RESULT, true);
                    }
                });

                return true;
            }
            else if (action.equals("stop")) {
                if (self.player == null) {
                    return false;
                }
                cordova.getActivity().runOnUiThread(new Runnable() {
                    public void run() {
                        self.player.stop();
                        new CallbackResponse(callbackContext).send(PluginResult.Status.NO_RESULT, true);
                    }
                });

                return true;
            }
            else if (action.equals("seekTo")) {
                if (self.player == null) {
                    return false;
                }
                final long seekTo = data.optLong(0, 0);
                cordova.getActivity().runOnUiThread(new Runnable() {
                    public void run() {
                        JSONObject payload = self.player.seekTo(seekTo);
                        new CallbackResponse(callbackContext).send(PluginResult.Status.OK, payload, true);
                    }
                });
                return true;
            }
            else if (action.equals("seekBy")) {
                if (self.player == null) {
                    return false;
                }
                final long seekBy = data.optLong(0, 0);
                cordova.getActivity().runOnUiThread(new Runnable() {
                    public void run() {
                        JSONObject payload = self.player.seekBy(seekBy);
                        new CallbackResponse(callbackContext).send(PluginResult.Status.OK, payload, true);
                    }
                });
                return true;
            }
            else if (action.equals("getState")) {
                if (self.player == null) {
                    return false;
                }
                cordova.getThreadPool().execute(new Runnable() {
                    public void run() {
                        JSONObject response = self.player.getPlayerState();
                        new CallbackResponse(callbackContext).send(PluginResult.Status.OK, response, false);
                    }
                });
                return true;
            }
            else if (action.equals("showController")) {
                if (self.player == null) {
                    return false;
                }
                cordova.getActivity().runOnUiThread(new Runnable() {
                    public void run() {
                        self.player.showController();
                        new CallbackResponse(callbackContext).send(PluginResult.Status.NO_RESULT, true);
                    }
                });
                return true;
            }
            else if (action.equals("hideController")) {
                if (self.player == null) {
                    return false;
                }
                cordova.getActivity().runOnUiThread(new Runnable() {
                    public void run() {
                        self.player.hideController();
                        new CallbackResponse(callbackContext).send(PluginResult.Status.NO_RESULT, true);
                    }
                });
                return true;
            }
            else if (action.equals("setController")) {
                if (self.player == null) {
                    return false;
                }
                final JSONObject controller = data.optJSONObject(0);
                cordova.getActivity().runOnUiThread(new Runnable() {
                    public void run() {
                        self.player.setController(controller);
                        new CallbackResponse(callbackContext).send(PluginResult.Status.NO_RESULT, true);
                    }
                });
                return true;
            }
            else if (action.equals("close")) {
                if (self.player == null) {
                    return false;
                }
                cordova.getActivity().runOnUiThread(new Runnable() {
                    public void run() {
                        self.player.close();
                        new CallbackResponse(callbackContext).send(PluginResult.Status.OK, false);
                    }
                });
                return true;
            } 
            else if (action.equals("setZIndex")) {
                cordova.getActivity().runOnUiThread(new Runnable() {
                    public void run() {
                        if (self.player != null) {
                            int zIndex = data.optInt(0);
                            self.player.setZIndex(zIndex);
                            new CallbackResponse(callbackContext).send(PluginResult.Status.NO_RESULT, true);
                        }
                    }
                });
                return true;

            } 
            else if (action.equals("play")) {
                    if (self.player == null) {
                        return false;
                    }
                    cordova.getActivity().runOnUiThread(new Runnable() {
                        public void run() {
                            self.player.play();
                            new CallbackResponse(callbackContext).send(PluginResult.Status.NO_RESULT, true);
                        }
                    });
                    return true;
            } 
            else if (action.equals("pause")) {
                    if (self.player == null) {
                        return false;
                    }
                    cordova.getActivity().runOnUiThread(new Runnable() {
                        public void run() {
                            self.player.pause();
                            new CallbackResponse(callbackContext).send(PluginResult.Status.NO_RESULT, true);
                        }
                    });
                    return true;
            } 
            else if (action.equals("setSubtitleTrack")) {
                if (self.player == null) {
                    return false;
                }
                final int trackIndex = data.optInt(0);
                cordova.getActivity().runOnUiThread(new Runnable() {
                    public void run() {
                        JSONObject response = self.player.setSubtitleTrack(trackIndex);
                        new CallbackResponse(callbackContext).send(PluginResult.Status.OK, response, true);
                    }
                });
                return true;
            } 
            else if (action.equals("setAudioTrack")) {
                if (self.player == null) {
                    return false;
                }
                final int trackIndex = data.optInt(0);
                cordova.getActivity().runOnUiThread(new Runnable() {
                    public void run() {
                        JSONObject response = self.player.setAudioTrack(trackIndex);
                        new CallbackResponse(callbackContext).send(PluginResult.Status.OK, response, true);
                    }
                });
                return true;
            } 
            else if (action.equals("subTitleOff")) {
                if (self.player == null) {
                    return false;
                }
                cordova.getActivity().runOnUiThread(new Runnable() {
                    public void run() {
                        JSONObject response = self.player.subTitleOff();
                        new CallbackResponse(callbackContext).send(PluginResult.Status.OK, response, true);
                    }
                });
                return true;
            
            } 
            else if (action.equals("setSubtitleStyle")) {
                if (self.player == null) {
                    return false;
                }
                final String textColor = data.optString(0, "#FFFFFF");        // Default white text
                final String backgroundColor = data.optString(1, "#80000000"); // Default semi-transparent black
                final String edgeColor = data.optString(2, "#000000");        // Default black edge
                final int edgeType = data.optInt(3, 1);                       // Default outline edge
                cordova.getActivity().runOnUiThread(new Runnable() {
                    public void run() {
                        JSONObject response = self.player.setSubtitleStyle(textColor, backgroundColor, edgeColor, edgeType);
                        new CallbackResponse(callbackContext).send(PluginResult.Status.OK, response, true);
                    }
                });
                return true;
            // } else if (action.equals("isTV")) {
            //     cordova.getActivity().runOnUiThread(new Runnable() {
            //         public void run() {
            //             JSONObject response = DeviceDetector.isTV(cordova.getActivity());
            //             new CallbackResponse(callbackContext).send(PluginResult.Status.OK, response, true);
            //         }
            //     });
            //     return true;
            } 
            else if (action.equals("setAspectRatio")) {
                if (self.player == null) {
                    return false;
                }
                final String aspectRatio = data.optString(0);
                cordova.getActivity().runOnUiThread(new Runnable() {
                    public void run() {
                        JSONObject response = self.player.setAspectRatio(aspectRatio);
                        new CallbackResponse(callbackContext).send(PluginResult.Status.OK, response, true);
                    }
                });
                return true;
            } 
            else if (action.equals("createPIPMode")) {
                if (self.player == null) {
                    return false;
                }
                cordova.getActivity().runOnUiThread(new Runnable() {
                    public void run() {
                        JSONObject response = self.player.createPIPMode();
                        new CallbackResponse(callbackContext).send(PluginResult.Status.OK, response, true);
                    }
                });
                return true;
            } 
            else if (action.equals("isPipModeSupported")) {
                if (self.player == null) {
                    return false;
                }
                cordova.getActivity().runOnUiThread(new Runnable() {
                    public void run() {
                        JSONObject response = self.player.isPipModeSupported();
                        new CallbackResponse(callbackContext).send(PluginResult.Status.OK, response, true);
                    }
                });
                return true;
            } 
            else if (action.equals("isPipMode")) {
                if (self.player == null) {
                    return false;
                }
                cordova.getActivity().runOnUiThread(new Runnable() {
                    public void run() {
                        JSONObject response = self.player.isPipMode();
                        new CallbackResponse(callbackContext).send(PluginResult.Status.OK, response, true);
                    }
                });
                return true;
            } 
            else if (action.equals("openExternal")) {
                /* Will Player TV (fork v26): abrir o stream num player
                   externo (VLC, MX Player...) a partir do JAVA — nunca
                   navegando a WebView para uma URL intent:. Na v24 o app
                   mostrava o aviso "nenhum player externo" e FECHAVA logo
                   em seguida: a navegação intent: é derrubada no
                   WebViewClient nativo, fora do alcance do try/catch do
                   JS. Aqui o startActivity roda com try/catch de
                   ActivityNotFoundException: sem player instalado, quem
                   volta é o callback de ERRO (o JS mostra o aviso) e
                   nenhuma exceção escapa — o app NÃO fecha. Não depende
                   de player existir (self.player pode ser null). */
                final String extUrl = data.optString(0, null);
                cordova.getActivity().runOnUiThread(new Runnable() {
                    public void run() {
                        JSONObject response = new JSONObject();
                        try {
                            if (extUrl == null || extUrl.length() == 0) {
                                throw new ActivityNotFoundException("empty url");
                            }
                            Intent intent = new Intent(Intent.ACTION_VIEW);
                            intent.setDataAndType(Uri.parse(extUrl), "video/*");
                            self.cordova.getActivity().startActivity(intent);
                            try { response.put("success", true); } catch (JSONException ignored) {}
                            new CallbackResponse(callbackContext).send(PluginResult.Status.OK, response, false);
                        } catch (ActivityNotFoundException e) {
                            try { response.put("success", false); response.put("message", "no external player"); } catch (JSONException ignored) {}
                            new CallbackResponse(callbackContext).send(PluginResult.Status.ERROR, response, false);
                        } catch (Exception e) {
                            try { response.put("success", false); response.put("message", String.valueOf(e.getMessage())); } catch (JSONException ignored) {}
                            new CallbackResponse(callbackContext).send(PluginResult.Status.ERROR, response, false);
                        }
                    }
                });
                return true;
            }
            else {
                new CallbackResponse(callbackContext).send(PluginResult.Status.INVALID_ACTION, false);
                return false;
            }
        }
        catch (Exception e) {
            new CallbackResponse(callbackContext).send(PluginResult.Status.JSON_EXCEPTION, false);
            return false;
        }
    }
    
}
