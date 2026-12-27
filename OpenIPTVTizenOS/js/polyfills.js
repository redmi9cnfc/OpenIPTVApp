/* OpenIPTV TizenOS 2.3+ Compatibility Polyfills (Chromium / WebKit TV engines) */
(function (global) {
  'use strict';

  /* Object.assign (Chrome 45+) */
  if (typeof Object.assign !== 'function') {
    Object.assign = function (target) {
      if (target === null || target === undefined) {
        throw new TypeError('Cannot convert undefined or null to object');
      }
      var to = Object(target);
      for (var i = 1; i < arguments.length; i++) {
        var src = arguments[i];
        if (src !== null && src !== undefined) {
          for (var key in src) {
            if (Object.prototype.hasOwnProperty.call(src, key)) {
              to[key] = src[key];
            }
          }
        }
      }
      return to;
    };
  }

  /* Array.prototype.find (Chrome 45+) */
  if (typeof Array.prototype.find !== 'function') {
    Array.prototype.find = function (predicate, thisArg) {
      var list = Object(this);
      var len = list.length >>> 0;
      for (var i = 0; i < len; i++) {
        var val = list[i];
        if (predicate.call(thisArg, val, i, list)) return val;
      }
      return undefined;
    };
  }

  /* Array.prototype.findIndex (Chrome 45+) */
  if (typeof Array.prototype.findIndex !== 'function') {
    Array.prototype.findIndex = function (predicate, thisArg) {
      var list = Object(this);
      var len = list.length >>> 0;
      for (var i = 0; i < len; i++) {
        if (predicate.call(thisArg, list[i], i, list)) return i;
      }
      return -1;
    };
  }

  /* fetch() polyfill via XMLHttpRequest (Chrome 42+) */
  if (typeof global.fetch !== 'function') {
    global.fetch = function (url, options) {
      return new Promise(function (resolve, reject) {
        var xhr = new XMLHttpRequest();
        var method = (options && options.method) || 'GET';
        xhr.open(method, url, true);
        if (options && options.headers) {
          for (var h in options.headers) {
            if (Object.prototype.hasOwnProperty.call(options.headers, h)) {
              try { xhr.setRequestHeader(h, options.headers[h]); } catch (e) {}
            }
          }
        }
        // Try arraybuffer so both .text() and binary .arrayBuffer() (EPG .gz) work
        xhr.responseType = 'arraybuffer';
        xhr.onload = function () {
          var buf = xhr.response || new ArrayBuffer(0);
          var ok = xhr.status >= 200 && xhr.status < 300;
          resolve({
            ok: ok,
            status: xhr.status,
            statusText: xhr.statusText || '',
            arrayBuffer: function () {
              return Promise.resolve(buf);
            },
            text: function () {
              if (typeof global.TextDecoder === 'function') {
                return Promise.resolve(new global.TextDecoder('utf-8').decode(new Uint8Array(buf)));
              }
              var bytes = new Uint8Array(buf);
              var str = '';
              for (var i = 0; i < bytes.length; i++) str += String.fromCharCode(bytes[i]);
              try { return Promise.resolve(decodeURIComponent(escape(str))); }
              catch (e) { return Promise.resolve(str); }
            },
            json: function () {
              return this.text().then(function (t) { return JSON.parse(t); });
            }
          });
        };
        xhr.onerror = function () { reject(new Error('Network error')); };
        xhr.ontimeout = function () { reject(new Error('Request timed out')); };
        xhr.timeout = 25000;
        xhr.send((options && options.body) || null);
      });
    };
  }
})(window);
