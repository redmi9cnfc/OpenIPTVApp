/* OpenIPTV TizenOS - Samsung TV Platform Adapter (Tizen 2.3 - 9.0+) */
(function (global) {
  'use strict';

  var REGISTERED_KEYS = [
    'ColorF0Red',
    'ColorF1Green',
    'ColorF2Yellow',
    'ColorF3Blue',
    'ChannelUp',
    'ChannelDown',
    'MediaPlayPause',
    'MediaPlay',
    'MediaPause',
    'MediaStop',
    'MediaRewind',
    'MediaFastForward',
    'Info',
    'Tools',
    'Exit',
    '0', '1', '2', '3', '4', '5', '6', '7', '8', '9'
  ];

  var YOUTUBE_APP_ID = '111299001912'; // Samsung TV YouTube App ID
  var SAMSUNG_BROWSER_ID = 'org.tizen.browser';

  var TizenPlatform = {
    YOUTUBE_APP_ID: YOUTUBE_APP_ID,
    SAMSUNG_BROWSER_ID: SAMSUNG_BROWSER_ID,

    KEYS: {
      LEFT: 37,
      UP: 38,
      RIGHT: 39,
      DOWN: 40,
      ENTER: 13,
      RETURN: 10009,
      RETURN_ALT: 461,
      ESC: 27,
      EXIT: 10182,
      RED: 403,
      GREEN: 404,
      YELLOW: 405,
      BLUE: 406,
      CH_UP: 427,
      CH_DOWN: 428,
      PAGE_UP: 33,
      PAGE_DOWN: 34,
      PLAY_PAUSE: 10252,
      PLAY: 415,
      PAUSE: 19,
      STOP: 413,
      REWIND: 412,
      FAST_FORWARD: 417,
      INFO: 457,
      TOOLS: 10135
    },

    isTizen: function () {
      return typeof global.tizen !== 'undefined' && !!global.tizen.application;
    },

    hasAVPlay: function () {
      return typeof global.webapis !== 'undefined' &&
        !!global.webapis.avplay &&
        typeof global.webapis.avplay.open === 'function';
    },

    registerKeys: function () {
      if (typeof global.tizen === 'undefined' || !global.tizen.tvinputdevice) return;
      var dev = global.tizen.tvinputdevice;
      for (var i = 0; i < REGISTERED_KEYS.length; i++) {
        try {
          dev.registerKey(REGISTERED_KEYS[i]);
        } catch (e) {
          // Some older/newer models omit specific optional keys (e.g. Tools); ignore gracefully
        }
      }
    },

    exit: function () {
      if (this.isTizen()) {
        try {
          global.tizen.application.getCurrentApplication().exit();
          return true;
        } catch (e) {}
      }
      return false;
    },

    openExternalUrl: function (url) {
      if (!url) return;
      if (this.isTizen() && global.tizen.ApplicationControl) {
        try {
          var appControl = new global.tizen.ApplicationControl(
            'http://tizen.org/appcontrol/operation/view',
            url,
            null,
            null,
            null
          );
          global.tizen.application.launchAppControl(
            appControl,
            null,
            function () {},
            function () {
              // Fallback directly to Samsung Internet Browser
              try {
                global.tizen.application.launchAppControl(
                  appControl,
                  SAMSUNG_BROWSER_ID,
                  function () {},
                  function () { try { global.open(url, '_blank'); } catch (e2) {} }
                );
              } catch (e1) {
                try { global.open(url, '_blank'); } catch (e3) {}
              }
            }
          );
          return;
        } catch (e) {}
      }
      try { global.open(url, '_blank'); } catch (e4) {}
    },

    openExternalApp: function (appId, fallbackUrl) {
      var self = this;
      if (this.isTizen() && appId) {
        try {
          global.tizen.application.launch(
            appId,
            function () {},
            function () {
              if (fallbackUrl) self.openExternalUrl(fallbackUrl);
            }
          );
          return;
        } catch (e) {}
      }
      if (fallbackUrl) this.openExternalUrl(fallbackUrl);
    },

    getDeviceInfo: function () {
      var info = {
        platform: this.isTizen() ? 'Samsung TizenOS' : 'Web Browser',
        model: '',
        firmware: '',
        tizenVersion: '',
        hasAVPlay: this.hasAVPlay()
      };
      try {
        if (typeof global.webapis !== 'undefined' && global.webapis.productinfo) {
          var pi = global.webapis.productinfo;
          if (typeof pi.getRealModel === 'function') info.model = pi.getRealModel();
          else if (typeof pi.getModel === 'function') info.model = pi.getModel();
          if (typeof pi.getFirmware === 'function') info.firmware = pi.getFirmware();
        }
      } catch (e) {}
      try {
        if (typeof global.tizen !== 'undefined' && global.tizen.systeminfo && global.tizen.systeminfo.getCapability) {
          info.tizenVersion = global.tizen.systeminfo.getCapability('http://tizen.org/feature/platform.version') || '';
        }
      } catch (e) {}
      return info;
    },

    bindLifecycle: function (onSuspend, onRestore) {
      document.addEventListener('visibilitychange', function () {
        if (document.hidden) {
          if (typeof onSuspend === 'function') onSuspend();
        } else {
          if (typeof onRestore === 'function') onRestore();
        }
      });
    },

    init: function (callbacks) {
      this.registerKeys();
      if (callbacks) {
        this.bindLifecycle(callbacks.onSuspend, callbacks.onRestore);
      }
    }
  };

  global.TizenPlatform = TizenPlatform;
})(window);
