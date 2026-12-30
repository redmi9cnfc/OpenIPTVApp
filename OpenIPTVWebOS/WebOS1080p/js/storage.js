/* OpenIPTV webOS - Persistent Storage (localStorage + IndexedDB) */
(function (global) {
  'use strict';

  var PREFIX = 'openiptv_v63_';
  var DB_NAME = 'openiptv_webos_db';
  var DB_VERSION = 1;

  function lsGet(key, fallback) {
    try {
      var raw = global.localStorage.getItem(PREFIX + key);
      if (raw === null || raw === undefined) return fallback;
      return JSON.parse(raw);
    } catch (e) {
      return fallback;
    }
  }

  function lsSet(key, value) {
    try {
      global.localStorage.setItem(PREFIX + key, JSON.stringify(value));
    } catch (e) {
      // Ignore quota errors gracefully
    }
  }

  var dbPromise = null;
  function openDb() {
    if (dbPromise) return dbPromise;
    dbPromise = new Promise(function (resolve) {
      if (!global.indexedDB) {
        resolve(null);
        return;
      }
      var req = global.indexedDB.open(DB_NAME, DB_VERSION);
      req.onupgradeneeded = function (ev) {
        var db = ev.target.result;
        if (!db.objectStoreNames.contains('kv')) {
          db.createObjectStore('kv');
        }
      };
      req.onsuccess = function (ev) { resolve(ev.target.result); };
      req.onerror = function () { resolve(null); };
    });
    return dbPromise;
  }

  function idbGet(key, fallback) {
    return openDb().then(function (db) {
      if (!db) return lsGet('idb_' + key, fallback);
      return new Promise(function (resolve) {
        var tx = db.transaction('kv', 'readonly');
        var req = tx.objectStore('kv').get(key);
        req.onsuccess = function () {
          resolve(req.result !== undefined ? req.result : fallback);
        };
        req.onerror = function () { resolve(fallback); };
      });
    });
  }

  function idbSet(key, value) {
    return openDb().then(function (db) {
      if (!db) {
        lsSet('idb_' + key, value);
        return;
      }
      return new Promise(function (resolve) {
        var tx = db.transaction('kv', 'readwrite');
        tx.objectStore('kv').put(value, key);
        tx.oncomplete = function () { resolve(); };
        tx.onerror = function () { resolve(); };
      });
    });
  }

  function idbClearAll() {
    return openDb().then(function (db) {
      if (!db) return;
      return new Promise(function (resolve) {
        var tx = db.transaction('kv', 'readwrite');
        tx.objectStore('kv').clear();
        tx.oncomplete = function () { resolve(); };
        tx.onerror = function () { resolve(); };
      });
    });
  }

  var Store = {
    getSettings: function () {
      var saved = lsGet('settings', {});
      return Object.assign({}, global.OpenIPTVModels.DEFAULT_SETTINGS, saved);
    },
    saveSettings: function (settings) {
      lsSet('settings', settings);
    },
    getPlaylists: function () {
      var hasInit = lsGet('has_init_playlists', false);
      var loaded = lsGet('playlists', []);
      if (!hasInit && (!loaded || !loaded.length)) {
        lsSet('has_init_playlists', true);
        var defs = JSON.parse(JSON.stringify(global.OpenIPTVModels.DEFAULT_PLAYLISTS));
        lsSet('playlists', defs);
        return defs;
      }
      return Array.isArray(loaded) ? loaded : [];
    },
    savePlaylists: function (list) { lsSet('playlists', list); },
    getEpgSources: function () {
      var hasInit = lsGet('has_init_epg', false);
      var loaded = lsGet('epg_sources', []);
      if (!hasInit && (!loaded || !loaded.length)) {
        lsSet('has_init_epg', true);
        var defs = JSON.parse(JSON.stringify(global.OpenIPTVModels.DEFAULT_EPG_SOURCES));
        lsSet('epg_sources', defs);
        return defs;
      }
      return Array.isArray(loaded) ? loaded : [];
    },
    saveEpgSources: function (list) { lsSet('epg_sources', list); },
    getFavorites: function () { return lsGet('favorites', []); },
    saveFavorites: function (arr) { lsSet('favorites', arr); },
    getPinned: function () { return lsGet('pinned', []); },
    savePinned: function (arr) { lsSet('pinned', arr); },
    getLockedChannels: function () { return lsGet('locked_channels', {}); },
    saveLockedChannels: function (map) { lsSet('locked_channels', map); },
    getLockedFolders: function () { return lsGet('locked_folders', {}); },
    saveLockedFolders: function (map) { lsSet('locked_folders', map); },
    getHiddenCategories: function () { return lsGet('hidden_categories', []); },
    saveHiddenCategories: function (arr) { lsSet('hidden_categories', arr); },
    getHiddenChannels: function () { return lsGet('hidden_channels', []); },
    saveHiddenChannels: function (arr) { lsSet('hidden_channels', arr); },
    getCustomCategoryMap: function () { return lsGet('custom_category_map', {}); },
    saveCustomCategoryMap: function (map) { lsSet('custom_category_map', map); },
    getRecentChannels: function () { return lsGet('recent_channels', []); },
    saveRecentChannels: function (arr) { lsSet('recent_channels', arr); },
    getViewingTimes: function () { return lsGet('viewing_times', {}); },
    saveViewingTimes: function (map) { lsSet('viewing_times', map); },
    getReminders: function () {
      var arr = lsGet('reminders', []);
      return Array.isArray(arr) ? arr : [];
    },
    saveReminders: function (arr) { lsSet('reminders', Array.isArray(arr) ? arr : []); },

    // Heavy data in IndexedDB
    loadChannelsCache: function (playlistId) {
      return idbGet('channels_' + playlistId, []);
    },
    saveChannelsCache: function (playlistId, channels) {
      return idbSet('channels_' + playlistId, channels);
    },
    loadEpgCache: function () {
      return idbGet('epg_cache', { programs: [], channelNames: {}, channelIcons: {}, updatedAt: 0 });
    },
    saveEpgCache: function (payload) {
      return idbSet('epg_cache', payload);
    },
    clearEpgCache: function () {
      return idbSet('epg_cache', { programs: [], channelNames: {}, channelIcons: {}, updatedAt: 0 });
    },
    exportBackup: function () {
      return {
        app: 'OpenIPTV',
        version: global.OpenIPTVModels.APP_VERSION,
        exportedAt: new Date().toISOString(),
        settings: this.getSettings(),
        playlists: this.getPlaylists(),
        epgSources: this.getEpgSources(),
        favorites: this.getFavorites(),
        pinned: this.getPinned(),
        lockedChannels: this.getLockedChannels(),
        lockedFolders: this.getLockedFolders(),
        hiddenCategories: this.getHiddenCategories(),
        hiddenChannels: this.getHiddenChannels(),
        customCategoryMap: this.getCustomCategoryMap(),
        recentChannels: this.getRecentChannels(),
        viewingTimes: this.getViewingTimes()
      };
    },
    importBackup: function (data) {
      if (!data || typeof data !== 'object') throw new Error('Invalid backup object');
      if (data.settings) this.saveSettings(Object.assign({}, global.OpenIPTVModels.DEFAULT_SETTINGS, data.settings));
      if (Array.isArray(data.playlists)) this.savePlaylists(data.playlists);
      if (Array.isArray(data.epgSources)) this.saveEpgSources(data.epgSources);
      if (Array.isArray(data.favorites)) this.saveFavorites(data.favorites);
      if (Array.isArray(data.pinned)) this.savePinned(data.pinned);
      if (data.lockedChannels && typeof data.lockedChannels === 'object') this.saveLockedChannels(data.lockedChannels);
      if (data.lockedFolders && typeof data.lockedFolders === 'object') this.saveLockedFolders(data.lockedFolders);
      if (Array.isArray(data.hiddenCategories)) this.saveHiddenCategories(data.hiddenCategories);
      if (Array.isArray(data.hiddenChannels)) this.saveHiddenChannels(data.hiddenChannels);
      if (data.customCategoryMap && typeof data.customCategoryMap === 'object') this.saveCustomCategoryMap(data.customCategoryMap);
      if (Array.isArray(data.recentChannels)) this.saveRecentChannels(data.recentChannels);
      if (data.viewingTimes && typeof data.viewingTimes === 'object') this.saveViewingTimes(data.viewingTimes);
    },
    clearCacheOnly: function () {
      return idbClearAll();
    },
    clearAllData: function () {
      var keysToRemove = [];
      for (var i = 0; i < global.localStorage.length; i++) {
        var k = global.localStorage.key(i);
        if (k && k.indexOf(PREFIX) === 0) keysToRemove.push(k);
      }
      keysToRemove.forEach(function (k) { global.localStorage.removeItem(k); });
      return idbClearAll();
    }
  };

  global.OpenIPTVStore = Store;
})(window);
