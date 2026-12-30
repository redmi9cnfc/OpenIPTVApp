/* OpenIPTV webOS - Main Application Controller & LG Remote Spatial Navigation */
(function (global) {
  'use strict';

  var M = global.OpenIPTVModels;
  var Store = global.OpenIPTVStore;
  var Icons = global.OpenIPTVIcons;

  var toastTimer = null;
  function showToast(msg) {
    var el = document.getElementById('toast');
    if (!el) return;
    el.textContent = String(msg || '');
    el.classList.add('visible');
    if (toastTimer) clearTimeout(toastTimer);
    toastTimer = setTimeout(function () { el.classList.remove('visible'); }, 2600);
  }
  global.showToast = showToast;

  function esc(s) {
    return String(s || '').replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
  }
  function escAttr(s) {
    return esc(s).replace(/'/g, '&#39;');
  }

  function withCorsProxy(url, proxy) {
    if (!proxy) return url;
    return proxy.indexOf('%s') !== -1 ? proxy.replace('%s', encodeURIComponent(url)) : (proxy + encodeURIComponent(url));
  }

  var app = {
    settings: Store.getSettings(),
    playlists: Store.getPlaylists(),
    epgSources: Store.getEpgSources(),
    favorites: Store.getFavorites(),
    pinned: Store.getPinned(),
    lockedChannels: Store.getLockedChannels(),
    lockedFolders: Store.getLockedFolders(),
    hiddenCategories: Store.getHiddenCategories(),
    hiddenChannels: Store.getHiddenChannels(),
    customCategoryMap: Store.getCustomCategoryMap(),
    recentChannels: Store.getRecentChannels(),
    viewingTimes: Store.getViewingTimes(),

    channels: [],
    epgPrograms: [],
    epgChannelNames: {},
    epgChannelIcons: {},
    epgIndex: { exact: {}, clean: {}, translit: {} },

    activeScreen: 'main',
    selectedCategory: 'All',
    selectedFolder: null,
    searchQuery: '',
    searchOpen: false,
    isLoading: false,
    isEpgLoading: false,
    playlistError: null,
    portalState: { mode: 'youtube', url: 'https://m.youtube.com', title: 'YouTube' },
    backExitState: { firstPressAt: null, lastPressAt: null },
    unlockedSessionUrls: {},
    unlockedFolders: {},

    getSelectedPlaylist: function () {
      return this.playlists.find(function (p) { return p.isSelected; }) || this.playlists[0] || null;
    },
    getChannels: function () { return this.channels; },
    isFavorite: function (url) { return this.favorites.indexOf(url) !== -1; },
    isPinned: function (url) { return this.pinned.indexOf(url) !== -1; },
    isChannelLocked: function (url) { return !!this.lockedChannels[url]; },
    isFolderLocked: function (name) { return !!this.lockedFolders[name]; },

    updateSetting: function (key, value) {
      this.settings[key] = value;
      Store.saveSettings(this.settings);
      if (key === 'language') global.I18n.apply(value);
      global.OpenIPTVEffects.applyTheme(this.settings);
      if (this.activeScreen === 'main') this.renderMain();
    },

    setScreen: function (name) {
      this.activeScreen = name;
      var screens = ['main', 'settings', 'player', 'portal'];
      screens.forEach(function (s) {
        var el = document.getElementById('screen-' + s);
        if (el) el.classList.toggle('active', s === name);
      });
      var barWrap = document.getElementById('main-bar-wrap');
      if (barWrap) barWrap.style.display = (name === 'main') ? '' : 'none';
      if (name === 'main') this.renderMain();
      else if (name === 'settings') global.OpenIPTVSettings.render(this);
      else if (name === 'portal') this.renderPortal();
    },

    getCategories: function () {
      var seen = {};
      var list = [];
      for (var i = 0; i < this.channels.length; i++) {
        var ch = this.channels[i];
        var cat = this.customCategoryMap[ch.url] || ch.category || 'Other';
        if (!seen[cat] && this.hiddenCategories.indexOf(cat) === -1) {
          seen[cat] = true;
          list.push(cat);
        }
      }
      if (this.settings.group_sort_order === 'Alphabetical') {
        list.sort(function (a, b) { return a.localeCompare(b); });
      }
      return ['All', 'Favorites', 'Recent'].concat(list);
    },

    getCategoryCounts: function () {
      var counts = { All: 0, Favorites: 0, Recent: 0 };
      var hiddenCh = {};
      this.hiddenChannels.forEach(function (u) { hiddenCh[u] = true; });
      var recentSet = {};
      this.recentChannels.forEach(function (r) { recentSet[r.url] = true; });
      for (var i = 0; i < this.channels.length; i++) {
        var ch = this.channels[i];
        if (hiddenCh[ch.url]) continue;
        counts.All++;
        if (this.isFavorite(ch.url)) counts.Favorites++;
        if (recentSet[ch.url]) counts.Recent++;
        var cat = this.customCategoryMap[ch.url] || ch.category || 'Other';
        counts[cat] = (counts[cat] || 0) + 1;
      }
      return counts;
    },

    getFilteredChannels: function () {
      var self = this;
      var q = this.searchQuery.trim().toLowerCase();
      var hiddenCh = {};
      this.hiddenChannels.forEach(function (u) { hiddenCh[u] = true; });
      var targetCat = this.settings.category_display_mode === 'Folders' ? this.selectedFolder : this.selectedCategory;

      var list;
      if (targetCat === 'Recent') {
        var byUrl = {};
        this.channels.forEach(function (c) { byUrl[c.url] = c; });
        list = this.recentChannels.map(function (r) { return byUrl[r.url] || r; });
      } else {
        list = this.channels.filter(function (ch) {
          if (hiddenCh[ch.url]) return false;
          if (!q) {
            if (targetCat === 'Favorites') return self.isFavorite(ch.url);
            if (targetCat && targetCat !== 'All') {
              var cat = self.customCategoryMap[ch.url] || ch.category || 'Other';
              return cat === targetCat;
            }
          }
          return true;
        });
      }

      if (q) {
        list = list.filter(function (ch) {
          return ch.name.toLowerCase().indexOf(q) !== -1 ||
            (ch.category && ch.category.toLowerCase().indexOf(q) !== -1);
        });
      }

      // Pinned first
      var pinnedSet = {};
      this.pinned.forEach(function (u) { pinnedSet[u] = true; });
      return list.slice().sort(function (a, b) {
        var ap = pinnedSet[a.url] ? 1 : 0;
        var bp = pinnedSet[b.url] ? 1 : 0;
        return bp - ap;
      });
    },

    getChannelDisplayIndex: function (channel) {
      var list = this.getFilteredChannels();
      for (var i = 0; i < list.length; i++) {
        if (list[i].url === channel.url) return i + 1;
      }
      return 0;
    },

    getCurrentProgram: function (channel) {
      return global.EpgMatcher.findProgramForChannel(channel, this.epgIndex, Date.now());
    },
    getNextProgram: function (current) {
      return global.EpgMatcher.findNextProgramForChannel(current, this.epgIndex);
    },
    getProgramsForChannel: function (channel) {
      return global.EpgMatcher.findProgramsForChannel(channel, this.epgIndex);
    },

    resolveLogo: function (ch) {
      if (ch.logoUrl) return ch.logoUrl;
      return global.EpgMatcher.resolveEpgIcon(ch, this.epgChannelIcons);
    },

    toggleFavorite: function (url) {
      var idx = this.favorites.indexOf(url);
      if (idx === -1) this.favorites.push(url);
      else this.favorites.splice(idx, 1);
      Store.saveFavorites(this.favorites);
    },

    togglePin: function (url) {
      var idx = this.pinned.indexOf(url);
      if (idx === -1) this.pinned.push(url);
      else this.pinned.splice(idx, 1);
      Store.savePinned(this.pinned);
    },

    recordChannelOpened: function (ch) {
      this.updateSetting('last_channel_url', ch.url);
      this.recentChannels = [ch].concat(this.recentChannels.filter(function (r) { return r.url !== ch.url; })).slice(0, 40);
      Store.saveRecentChannels(this.recentChannels);
    },

    addViewingTime: function (url, deltaMs) {
      this.viewingTimes[url] = (this.viewingTimes[url] || 0) + deltaMs;
      Store.saveViewingTimes(this.viewingTimes);
    },

    hideCategory: function (cat) {
      if (this.hiddenCategories.indexOf(cat) === -1) {
        this.hiddenCategories.push(cat);
        Store.saveHiddenCategories(this.hiddenCategories);
      }
    },
    unhideCategory: function (cat) {
      this.hiddenCategories = this.hiddenCategories.filter(function (c) { return c !== cat; });
      Store.saveHiddenCategories(this.hiddenCategories);
    },
    hideChannel: function (url) {
      if (this.hiddenChannels.indexOf(url) === -1) {
        this.hiddenChannels.push(url);
        Store.saveHiddenChannels(this.hiddenChannels);
      }
    },
    unhideAllChannels: function () {
      this.hiddenChannels = [];
      Store.saveHiddenChannels(this.hiddenChannels);
    },

    selectPlaylist: function (id) {
      var self = this;
      this.playlists = this.playlists.map(function (p) {
        return Object.assign({}, p, { isSelected: p.id === id });
      });
      Store.savePlaylists(this.playlists);
      this.selectedFolder = null;
      this.selectedCategory = 'All';
      var pl = this.getSelectedPlaylist();
      if (pl) {
        Store.loadChannelsCache(pl.id).then(function (cached) {
          if (cached && cached.length) {
            self.channels = cached;
            self.renderMain();
          }
          self.fetchPlaylist(pl, true);
        });
      }
    },

    deletePlaylist: function (idx) {
      var removed = this.playlists.splice(idx, 1)[0];
      if (removed && removed.isSelected && this.playlists.length) {
        this.playlists[0].isSelected = true;
      }
      Store.savePlaylists(this.playlists);
      showToast(global.tr('Плейлист удалён'));
      if (this.playlists.length) this.selectPlaylist(this.getSelectedPlaylist().id);
      else { this.channels = []; this.renderMain(); }
    },

    deleteEpgSource: function (idx) {
      this.epgSources.splice(idx, 1);
      Store.saveEpgSources(this.epgSources);
    },

    refreshSelectedPlaylist: function () {
      var pl = this.getSelectedPlaylist();
      if (pl) this.fetchPlaylist(pl, true);
    },

    fetchPlaylist: function (playlist, force) {
      var self = this;
      if (!playlist || !playlist.url) return Promise.resolve();
      if (playlist.url.indexOf('local:') === 0) return Promise.resolve();
      this.isLoading = true;
      this.playlistError = null;
      this.renderMain();

      var url = withCorsProxy(playlist.url, this.settings.cors_proxy);
      return fetch(url)
        .then(function (res) {
          if (!res.ok) throw new Error('HTTP ' + res.status);
          return res.text();
        })
        .then(function (text) {
          var parsed = global.M3uParser.parseWithEpg(text);
          if (!parsed.channels.length) throw new Error('No channels found in playlist');
          self.channels = parsed.channels;
          self.playlistError = null;
          playlist.channelCount = parsed.channels.length;
          playlist.lastUpdatedTime = Date.now();
          Store.savePlaylists(self.playlists);
          Store.saveChannelsCache(playlist.id, parsed.channels);

          // Auto-discover EPG URL from M3U header
          if (parsed.epgUrls && parsed.epgUrls.length) {
            var added = false;
            parsed.epgUrls.forEach(function (eu) {
              var exists = self.epgSources.some(function (s) { return s.url === eu; });
              if (!exists) {
                self.epgSources.push({
                  id: M.generateUuid(),
                  name: 'EPG (' + eu.split('/')[2] + ')',
                  url: eu,
                  enabled: true,
                  autoUpdateInterval: 'On launch',
                  lastUpdatedTime: 0,
                  timeOffsetHours: 0
                });
                added = true;
              }
            });
            if (added) Store.saveEpgSources(self.epgSources);
          }
        })
        .catch(function (err) {
          self.playlistError = String(err && err.message ? err.message : err);
        })
        .then(function () {
          self.isLoading = false;
          self.renderMain();
        });
    },

    refreshAllEpg: function () {
      var self = this;
      var enabled = this.epgSources.filter(function (s) { return s.enabled; });
      if (!enabled.length || this.isEpgLoading) return;
      this.isEpgLoading = true;
      this.renderControlBar();
      showToast(global.tr('Загрузка EPG...'));

      var allProgs = [];
      var names = {};
      var icons = {};
      var chain = Promise.resolve();

      enabled.forEach(function (src) {
        chain = chain.then(function () {
          var target = withCorsProxy(src.url, self.settings.cors_proxy);
          return fetch(target)
            .then(function (r) {
              if (!r.ok) throw new Error('HTTP ' + r.status);
              return r.arrayBuffer();
            })
            .then(function (buf) { return global.XmlTvParser.decompressIfNeeded(buf); })
            .then(function (xml) {
              var parsed = global.XmlTvParser.parse(xml, src.url, src.timeOffsetHours || 0);
              allProgs = allProgs.concat(parsed.programs);
              Object.assign(names, parsed.channelNames);
              Object.assign(icons, parsed.channelIcons);
              src.lastUpdatedTime = Date.now();
            })
            .catch(function () { /* continue other sources */ });
        });
      });

      chain.then(function () {
        self.epgPrograms = allProgs;
        self.epgChannelNames = names;
        self.epgChannelIcons = icons;
        self.epgIndex = global.EpgMatcher.buildIndex(allProgs, names);
        Store.saveEpgSources(self.epgSources);
        Store.saveEpgCache({ programs: allProgs, channelNames: names, channelIcons: icons, updatedAt: Date.now() });
        showToast(allProgs.length ? global.tr('Загружено {0} программ ({1})', allProgs.length, 'EPG') : global.tr('EPG пуст'));
      }).then(function () {
        self.isEpgLoading = false;
        self.renderMain();
      }, function () {
        self.isEpgLoading = false;
        self.renderMain();
      });
    },

    clearEpgCache: function () {
      var self = this;
      this.epgPrograms = [];
      this.epgChannelNames = {};
      this.epgChannelIcons = {};
      this.epgIndex = { exact: {}, clean: {}, translit: {} };
      return Store.clearEpgCache().then(function () {
        showToast(global.tr('EPG очищен'));
      });
    },

    openExternalUrl: function (url) {
      if (global.webOS && global.webOS.service) {
        try {
          global.webOS.service.request('luna://com.webos.applicationManager', {
            method: 'launch',
            parameters: { id: 'com.webos.app.browser', params: { target: url } },
            onFailure: function () { global.open(url, '_blank'); }
          });
          return;
        } catch (e) {}
      }
      global.open(url, '_blank');
    },

    /* ==================== Control Bar ==================== */
    renderControlBar: function () {
      var self = this;
      var bar = document.getElementById('main-control-bar');
      if (!bar) return;
      var ic = Icons.svg;
      var tr = global.tr;
      var pl = this.getSelectedPlaylist();
      var mode = this.settings.category_display_mode;
      var modeIcon = mode === 'Folders' ? 'folder' : (mode === 'Chips' ? 'chips' : (mode === 'Tabs' ? 'tabs' : (mode === 'Dropdown' ? 'list' : 'sidebar')));

      bar.innerHTML =
        '<button class="brand-group focusable btn-focus-scale" id="bar-playlist-btn" title="' + tr('Выберите плейлист') + '">' +
          '<img class="brand-logo" src="assets/logo.png" alt="OpenIPTV" onerror="this.style.display=\'none\'">' +
          '<span class="brand-title">OpenIPTV</span>' +
          '<span class="playlist-badge-name">' + esc(pl ? pl.name : '') + '</span>' +
          ic('chevronDown', 18) +
        '</button>' +
        '<div class="bar-spacer"></div>' +
        (this.settings.show_clock ? '<span class="live-clock" id="bar-clock">' + M.formatTimeHHMM(Date.now()) + '</span>' : '') +
        '<div class="bar-actions">' +
          (this.isEpgLoading ? '<div class="expressive-spinner" style="width:22px;height:22px;border-width:3px;margin-right:4px;"></div>' : '') +
          '<button class="icon-btn focusable btn-focus-scale" id="btn-search" title="' + tr('Поиск') + '">' + ic('search', 20) + '</button>' +
          '<button class="icon-btn focusable btn-focus-scale" id="btn-mode" title="' + tr('Режим отображения категорий') + '">' + ic(modeIcon, 20) + '</button>' +
          '<button class="icon-btn focusable btn-focus-scale" id="btn-epg-search" title="' + tr('Поиск по телепрограмме') + '">' + ic('epgSearch', 20) + '</button>' +
          '<button class="icon-btn focusable btn-focus-scale" id="btn-refresh" title="' + tr('Обновить плейлист') + '">' + ic('refresh', 20) + '</button>' +
          '<button class="icon-btn yt focusable btn-focus-scale" id="btn-yt" title="YouTube">' + ic('youtube', 20) + '</button>' +
          '<button class="icon-btn rt focusable btn-focus-scale" id="btn-rt" title="RuTube">' + ic('rutube', 20) + '</button>' +
          '<button class="icon-btn br focusable btn-focus-scale" id="btn-br" title="Browser">' + ic('globe', 20) + '</button>' +
          '<button class="icon-btn msx focusable btn-focus-scale" id="btn-msx" title="MSX">' + ic('tv', 20) + '</button>' +
          '<button class="icon-btn focusable btn-focus-scale" id="btn-settings" title="' + tr('Настройки') + '">' + ic('settings', 20) + '</button>' +
        '</div>';

      document.getElementById('bar-playlist-btn').onclick = function () { self.openPlaylistSwitcher(); };
      document.getElementById('btn-search').onclick = function () { self.toggleSearch(); };
      document.getElementById('btn-mode').onclick = function () {
        var order = ['Folders', 'Chips', 'Tabs', 'Dropdown', 'Sidebar'];
        var next = order[(order.indexOf(mode) + 1) % order.length];
        self.selectedFolder = null;
        self.updateSetting('category_display_mode', next);
      };
      document.getElementById('btn-epg-search').onclick = function () { self.openEpgSearchModal(); };
      document.getElementById('btn-refresh').onclick = function () { self.refreshSelectedPlaylist(); self.refreshAllEpg(); };
      document.getElementById('btn-yt').onclick = function () { self.openPortal('youtube', 'https://m.youtube.com', 'YouTube'); };
      document.getElementById('btn-rt').onclick = function () { self.openPortal('rutube', 'https://rutube.ru', 'RuTube'); };
      document.getElementById('btn-br').onclick = function () { self.openPortal('browser', 'https://google.com', 'Browser'); };
      document.getElementById('btn-msx').onclick = function () { self.openPortal('msx', self.settings.msx_start_url || 'http://msx.benzac.de', 'Media Station X'); };
      document.getElementById('btn-settings').onclick = function () { self.setScreen('settings'); };
    },

    toggleSearch: function () {
      this.searchOpen = !this.searchOpen;
      var bar = document.getElementById('main-search-bar');
      var inp = document.getElementById('main-search-input');
      document.getElementById('search-bar-icon').innerHTML = Icons.svg('search', 20);
      document.getElementById('main-search-clear').innerHTML = Icons.svg('close', 18);
      if (bar) bar.classList.toggle('open', this.searchOpen);
      if (inp) {
        inp.placeholder = global.tr('Поиск…');
        if (this.searchOpen) inp.focus();
        else { inp.value = ''; this.searchQuery = ''; this.renderMain(); }
      }
    },

    /* ==================== Main Screen ==================== */
    getCatDisplayName: function (cat) {
      if (cat === 'All') return global.tr('Все');
      if (cat === 'Favorites') return global.tr('Избранное');
      if (cat === 'Recent') return global.tr('Недавние');
      return cat;
    },

    renderMain: function () {
      var self = this;
      this.renderControlBar();
      var sidebar = document.getElementById('sidebar-cats');
      var content = document.getElementById('main-content');
      var previewPane = document.getElementById('preview-pane');
      if (!content || !sidebar) return;
      var tr = global.tr;
      var ic = Icons.svg;
      var s = this.settings;
      var mode = s.category_display_mode || 'Folders';
      var cats = this.getCategories();
      var counts = this.getCategoryCounts();

      previewPane.style.display = s.enable_channel_preview ? 'flex' : 'none';
      sidebar.style.display = mode === 'Sidebar' ? 'flex' : 'none';
      content.classList.toggle('motion-blur', !!s.motion_blur);

      if (mode === 'Sidebar') {
        sidebar.innerHTML = cats.map(function (c) {
          var vis = global.CategoryIconResolver.resolve(c, s.dynamic_category_icons);
          var vHtml = vis.type === 'flag' ? '<span>' + vis.value + '</span>' : ic(vis.value, 18);
          return '<button class="sidebar-cat-item focusable ' + (self.selectedCategory === c ? 'active' : '') + '" data-cat="' + escAttr(c) + '">' +
            vHtml + '<span style="flex:1;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;">' + esc(self.getCatDisplayName(c)) + '</span>' +
            '<span class="count-pill">' + (counts[c] || 0) + '</span></button>';
        }).join('');
        sidebar.querySelectorAll('[data-cat]').forEach(function (b) {
          b.onclick = function () { self.selectedCategory = b.getAttribute('data-cat'); self.renderMain(); };
        });
      }

      if (this.isLoading && !this.channels.length) {
        content.innerHTML = '<div class="empty-state"><div class="expressive-spinner"></div><div>' + tr('Загрузка плейлиста…') + '</div></div>';
        return;
      }

      if (this.playlistError && !this.channels.length) {
        content.innerHTML = '<div class="empty-state">' +
          '<h2 style="color:var(--text);">' + tr('Ошибка загрузки плейлиста') + '</h2>' +
          '<p>' + esc(this.playlistError) + '</p>' +
          '<div class="chips-wrap">' +
            '<button class="pill-btn primary focusable" id="retry-pl-btn">' + tr('Повторить') + '</button>' +
            '<button class="pill-btn focusable" id="open-pl-settings">' + tr('Плейлисты и EPG') + '</button>' +
          '</div></div>';
        document.getElementById('retry-pl-btn').onclick = function () { self.refreshSelectedPlaylist(); };
        document.getElementById('open-pl-settings').onclick = function () { global.OpenIPTVSettings.openPlaylists(self); };
        return;
      }

      if (!this.channels.length) {
        content.innerHTML = '<div class="empty-state">' +
          '<h2 style="color:var(--text);">' + tr('Плейлисты не найдены') + '</h2>' +
          '<p>' + tr('Добавьте свой первый плейлист') + '</p>' +
          '<button class="pill-btn primary focusable" id="empty-add-pl">' + ic('plus', 18) + ' ' + tr('Добавить плейлист') + '</button></div>';
        document.getElementById('empty-add-pl').onclick = function () { self.openAddPlaylistModal(); };
        return;
      }

      var html = '';

      // Continue Watching row (channels with viewingTime > 0)
      var cw = this.recentChannels.filter(function (c) { return (self.viewingTimes[c.url] || 0) > 0; }).slice(0, 6);
      if (cw.length && !this.searchQuery && (!this.selectedFolder || mode !== 'Folders')) {
        html += '<div class="section-heading">' + tr('Продолжить просмотр') + '</div><div class="continue-row">' +
          cw.map(function (ch) {
            var logo = self.resolveLogo(ch);
            return '<button class="continue-card glass-surface focusable card-focus-scale" data-cw-url="' + escAttr(ch.url) + '">' +
              '<div class="channel-logo-box" style="width:44px;height:44px;">' + (logo ? '<img src="' + escAttr(logo) + '" onerror="this.style.display=\'none\'">' : esc(ch.name.slice(0, 2).toUpperCase())) + '</div>' +
              '<div style="min-width:0;flex:1;"><div class="channel-name">' + esc(ch.name) + '</div>' +
              '<div class="channel-epg">' + esc(M.formatDurationShort(self.viewingTimes[ch.url])) + '</div></div></button>';
          }).join('') + '</div>';
      }

      // Folders root view (first card = Media Station X, just like Android MainScreen.kt)
      if (mode === 'Folders' && !this.selectedFolder && !this.searchQuery) {
        var msxCardHtml = '<button class="folder-card glass-surface focusable card-focus-scale" id="msx-folder-card">' +
          '<div class="folder-visual">' + ic('tv', 46) + '</div>' +
          '<div class="folder-title">Media Station X</div>' +
          '<div class="folder-count">1 ' + tr('канал') + '</div>' +
        '</button>';
        html += '<div class="folders-grid">' + msxCardHtml + cats.map(function (c) {
          var vis = global.CategoryIconResolver.resolve(c, s.dynamic_category_icons);
          var vHtml = vis.type === 'flag'
            ? '<div class="folder-flag">' + vis.value + '</div>'
            : '<div class="folder-visual">' + ic(vis.value, 46) + '</div>';
          var locked = self.isFolderLocked(c);
          return '<button class="folder-card glass-surface focusable card-focus-scale" data-folder="' + escAttr(c) + '">' +
            (locked ? '<span class="folder-lock-dot">' + ic('lock', 20) + '</span>' : '') +
            vHtml +
            '<div class="folder-title">' + esc(self.getCatDisplayName(c)) + '</div>' +
            '<div class="folder-count">' + (counts[c] || 0) + ' ' + tr('каналов') + '</div>' +
          '</button>';
        }).join('') + '</div>';
        content.innerHTML = html;
        var msxFolderBtn = document.getElementById('msx-folder-card');
        if (msxFolderBtn) {
          msxFolderBtn.onclick = function () {
            self.openPortal('msx', self.settings.msx_start_url || 'http://msx.benzac.de', 'Media Station X');
          };
        }
        content.querySelectorAll('[data-folder]').forEach(function (btn) {
          var fName = btn.getAttribute('data-folder');
          btn.onclick = function () { self.openFolder(fName); };
          btn.oncontextmenu = function (e) { e.preventDefault(); self.openFolderMenu(fName); };
        });
        this.bindContinueWatching(content);
        return;
      }

      // Category header / strips
      if (mode === 'Folders' && this.selectedFolder && s.show_folder_header_and_back) {
        html += '<div class="folder-header-bar">' +
          '<button class="pill-btn focusable" id="back-to-folders-btn">' + tr('← Назад к папкам') + '</button>' +
          '<h2 style="font-size:1.3em;font-weight:800;">' + esc(this.getCatDisplayName(this.selectedFolder)) + '</h2>' +
          '<span class="count-pill">' + (counts[this.selectedFolder] || 0) + '</span>' +
        '</div>';
      } else if (mode === 'Chips') {
        html += '<div class="cat-strip">' + cats.map(function (c) {
          return '<button class="cat-chip focusable ' + (self.selectedCategory === c ? 'active' : '') + '" data-cat="' + escAttr(c) + '">' +
            esc(self.getCatDisplayName(c)) + ' <span style="opacity:0.7;">' + (counts[c] || 0) + '</span></button>';
        }).join('') + '</div>';
      } else if (mode === 'Tabs') {
        html += '<div class="cat-tabs">' + cats.map(function (c) {
          return '<button class="cat-tab focusable ' + (self.selectedCategory === c ? 'active' : '') + '" data-cat="' + escAttr(c) + '">' +
            esc(self.getCatDisplayName(c)) + '</button>';
        }).join('') + '</div>';
      } else if (mode === 'Dropdown') {
        html += '<div class="cat-dropdown-row"><select class="cat-dropdown-select focusable" id="cat-dd-select">' +
          cats.map(function (c) {
            return '<option value="' + escAttr(c) + '"' + (self.selectedCategory === c ? ' selected' : '') + '>' +
              esc(self.getCatDisplayName(c)) + ' (' + (counts[c] || 0) + ')</option>';
          }).join('') + '</select></div>';
      }

      // Channels Grid (cap DOM to 400 visible cards at once for smooth TV scrolling, with Load more)
      var list = this.getFilteredChannels();
      var visibleList = list.slice(0, 400);
      var layoutClass = 'layout-' + (s.list_size || 'Standard');
      html += '<div class="channels-grid ' + layoutClass + '">' +
        visibleList.map(function (ch, i) {
          var logo = self.resolveLogo(ch);
          var epg = self.getCurrentProgram(ch);
          var next = epg ? self.getNextProgram(epg) : null;
          var pct = 0;
          if (epg) {
            var now = Date.now();
            pct = Math.max(0, Math.min(1, (now - epg.startTime) / Math.max(1, epg.endTime - epg.startTime)));
          }
          var fav = self.isFavorite(ch.url);
          var pin = self.isPinned(ch.url);
          var lock = self.isChannelLocked(ch.url);

          return '<button class="channel-card glass-surface focusable card-focus-scale" data-ch-idx="' + i + '">' +
            '<div class="channel-top">' +
              '<div class="channel-logo-box">' + (logo ? '<img src="' + escAttr(logo) + '" loading="lazy" onerror="this.style.display=\'none\'">' : esc((ch.name || '?').slice(0, 2).toUpperCase())) + '</div>' +
              '<div class="channel-info">' +
                '<div class="channel-name-row">' +
                  (s.show_channel_numbers ? '<span class="channel-num">' + (i + 1) + '</span>' : '') +
                  '<span class="channel-name">' + esc(ch.name) + '</span>' +
                '</div>' +
                '<div class="channel-epg">' + (epg ? esc(epg.title) : esc(ch.category || '')) + '</div>' +
                (next && s.list_size !== 'CompactList' ? '<div class="channel-epg-next">' + M.formatTimeHHMM(next.startTime) + ' · ' + esc(next.title) + '</div>' : '') +
              '</div>' +
              '<div class="channel-badges">' +
                (pin ? '<span class="badge-pin">' + ic('pin', 16) + '</span>' : '') +
                (fav ? '<span class="badge-star">' + ic('star', 16) + '</span>' : '') +
                (lock ? '<span class="badge-lock">' + ic('lock', 16) + '</span>' : '') +
              '</div>' +
            '</div>' +
            (epg ? global.OpenIPTVEffects.renderEpgProgress(pct, s.epg_progress_style) : '') +
          '</button>';
        }).join('') + '</div>';

      if (list.length > 400) {
        html += '<div style="text-align:center;color:var(--text-muted);padding-bottom:20px;">' + (list.length - 400) + '+ ' + tr('каналов') + ' — ' + tr('Поиск…') + '</div>';
      }

      content.innerHTML = html;

      var backFolderBtn = document.getElementById('back-to-folders-btn');
      if (backFolderBtn) backFolderBtn.onclick = function () { self.selectedFolder = null; self.renderMain(); };

      content.querySelectorAll('[data-cat]').forEach(function (b) {
        b.onclick = function () { self.selectedCategory = b.getAttribute('data-cat'); self.renderMain(); };
      });
      var dd = document.getElementById('cat-dd-select');
      if (dd) dd.onchange = function () { self.selectedCategory = dd.value; self.renderMain(); };

      content.querySelectorAll('[data-ch-idx]').forEach(function (btn) {
        var ch = visibleList[parseInt(btn.getAttribute('data-ch-idx'), 10)];
        btn.onclick = function () { self.openChannelWithLockCheck(ch); };
        btn.oncontextmenu = function (e) { e.preventDefault(); self.openChannelMenu(ch); };
        btn.onfocus = function () { if (s.enable_channel_preview) self.updatePreview(ch); };
      });
      this.bindContinueWatching(content);
    },

    bindContinueWatching: function (root) {
      var self = this;
      root.querySelectorAll('[data-cw-url]').forEach(function (btn) {
        btn.onclick = function () {
          var url = btn.getAttribute('data-cw-url');
          var ch = self.channels.find(function (c) { return c.url === url; }) || self.recentChannels.find(function (c) { return c.url === url; });
          if (ch) self.openChannelWithLockCheck(ch);
        };
      });
    },

    updatePreview: function (ch) {
      var pv = document.getElementById('preview-video');
      var info = document.getElementById('preview-info');
      if (!pv || !info || !ch) return;
      pv.muted = !this.settings.enable_preview_audio;
      pv.src = ch.url;
      var pp = pv.play();
      if (pp && typeof pp.catch === 'function') pp.catch(function () {});
      var epg = this.getCurrentProgram(ch);
      var next = epg ? this.getNextProgram(epg) : null;
      var pct = 0;
      var timeStr = '';
      if (epg) {
        pct = Math.max(0, Math.min(1, (Date.now() - epg.startTime) / Math.max(1, epg.endTime - epg.startTime)));
        timeStr = M.formatTimeHHMM(epg.startTime) + '–' + M.formatTimeHHMM(epg.endTime) + ' · ';
      }
      info.innerHTML =
        '<div style="display:flex;align-items:center;margin-bottom:6px;">' +
          '<span class="live-dot-badge" style="margin-right:10px;">● ' + global.tr('Прямой эфир') + '</span>' +
          '<span class="preview-title">' + esc(ch.name) + '</span>' +
        '</div>' +
        '<div class="preview-epg">' + (epg ? '<strong>' + timeStr + '</strong>' + esc(epg.title) : global.tr('Нет информации о программе')) + '</div>' +
        (epg ? '<div style="margin-top:10px;">' + global.OpenIPTVEffects.renderEpgProgress(pct, this.settings.epg_progress_style) + '</div>' : '') +
        (next ? '<div class="preview-next">→ ' + M.formatTimeHHMM(next.startTime) + ' · ' + esc(next.title) + '</div>' : '');
    },

    openFolder: function (name) {
      var self = this;
      if (this.isFolderLocked(name) && !this.unlockedFolders[name]) {
        this.promptPin(this.lockedFolders[name], function () {
          self.unlockedFolders[name] = true;
          self.selectedFolder = name;
          self.renderMain();
        });
        return;
      }
      this.selectedFolder = name;
      this.renderMain();
    },

    openChannelWithLockCheck: function (ch) {
      var self = this;
      if (this.isChannelLocked(ch.url) && !this.unlockedSessionUrls[ch.url]) {
        this.promptPin(this.lockedChannels[ch.url] || this.settings.parental_pin, function () {
          self.unlockedSessionUrls[ch.url] = true;
          global.OpenIPTVPlayer.openChannel(ch);
        });
        return;
      }
      global.OpenIPTVPlayer.openChannel(ch);
    },

    /* ==================== Modals & Menus ==================== */
    openModal: function (innerHtml, onReady) {
      var bd = document.getElementById('modal-backdrop');
      var box = document.getElementById('modal-box');
      if (!bd || !box) return;
      box.innerHTML = innerHtml;
      bd.classList.add('open');
      box.querySelectorAll('[data-close-modal]').forEach(function (b) { b.onclick = function () { app.closeModal(); }; });
      if (onReady) onReady(box);
      var first = box.querySelector('.focusable');
      if (first) first.focus();
    },

    closeModal: function () {
      var bd = document.getElementById('modal-backdrop');
      if (bd) bd.classList.remove('open');
    },

    isModalOpen: function () {
      var bd = document.getElementById('modal-backdrop');
      return !!(bd && bd.classList.contains('open'));
    },

    promptPin: function (storedHash, onOk) {
      var self = this;
      var tr = global.tr;
      var html = '<div class="modal-title">' + tr('Введите PIN-код') + '</div>' +
        '<input type="password" class="form-input focusable" id="pin-check-inp" maxlength="12" placeholder="••••">' +
        '<div class="modal-actions">' +
          '<button class="pill-btn focusable" data-close-modal="1">' + tr('Отмена') + '</button>' +
          '<button class="pill-btn primary focusable" id="pin-check-ok">' + tr('Открыть') + '</button>' +
        '</div>';
      this.openModal(html, function (box) {
        function submit() {
          var val = box.querySelector('#pin-check-inp').value;
          M.verifyPin(val, storedHash).then(function (ok) {
            if (ok) { self.closeModal(); onOk(); }
            else showToast(tr('Неверный PIN-код'));
          });
        }
        box.querySelector('#pin-check-ok').onclick = submit;
        box.querySelector('#pin-check-inp').onkeydown = function (e) { if (e.key === 'Enter') submit(); };
      });
    },

    openSetPinModal: function (onDone) {
      var self = this;
      var tr = global.tr;
      var html = '<div class="modal-title">' + tr('Установить PIN') + '</div>' +
        '<input type="password" class="form-input focusable" id="new-pin-inp" maxlength="12" placeholder="0000">' +
        '<div class="modal-actions">' +
          '<button class="pill-btn focusable" data-close-modal="1">' + tr('Отмена') + '</button>' +
          '<button class="pill-btn primary focusable" id="save-pin-btn">' + tr('Сохранить') + '</button>' +
        '</div>';
      this.openModal(html, function (box) {
        box.querySelector('#save-pin-btn').onclick = function () {
          var v = box.querySelector('#new-pin-inp').value.trim();
          if (!v) return;
          M.hashPin(v).then(function (h) {
            self.updateSetting('parental_pin', h);
            self.closeModal();
            showToast(tr('PIN-код установлен'));
            if (onDone) onDone();
          });
        };
      });
    },

    openPlaylistSwitcher: function () {
      var self = this;
      var tr = global.tr;
      var ic = Icons.svg;
      var html = '<div class="modal-title">' + tr('Выберите плейлист') + '</div><div class="menu-list">' +
        this.playlists.map(function (pl, i) {
          return '<button class="menu-item-btn focusable" data-sw="' + i + '" style="' + (pl.isSelected ? 'border-color:var(--primary);color:var(--primary);' : '') + '">' +
            ic('list', 18) + '<span style="flex:1;">' + esc(pl.name) + '</span>' +
            '<span class="count-pill">' + (pl.channelCount || 0) + '</span></button>';
        }).join('') +
        '</div><div class="modal-actions">' +
          '<button class="pill-btn focusable" id="sw-add-pl">' + ic('plus', 16) + ' ' + tr('Добавить плейлист') + '</button>' +
          '<button class="pill-btn focusable" data-close-modal="1">' + tr('Закрыть') + '</button>' +
        '</div>';
      this.openModal(html, function (box) {
        box.querySelectorAll('[data-sw]').forEach(function (b) {
          b.onclick = function () {
            var pl = self.playlists[parseInt(b.getAttribute('data-sw'), 10)];
            self.closeModal();
            if (pl) self.selectPlaylist(pl.id);
          };
        });
        box.querySelector('#sw-add-pl').onclick = function () { self.openAddPlaylistModal(); };
      });
    },

    openAddPlaylistModal: function () {
      var self = this;
      var tr = global.tr;
      var html = '<div class="modal-title">' + tr('Добавить плейлист') + '</div>' +
        '<div class="form-field"><label>' + tr('Название') + '</label><input class="form-input focusable" id="pl-name" placeholder="My IPTV"></div>' +
        '<div class="form-field"><label>' + tr('URL адрес') + '</label><input class="form-input focusable" id="pl-url" placeholder="https://example.com/list.m3u"></div>' +
        '<div class="modal-actions">' +
          '<button class="pill-btn focusable" data-close-modal="1">' + tr('Отмена') + '</button>' +
          '<button class="pill-btn primary focusable" id="pl-save">' + tr('Добавить') + '</button>' +
        '</div>';
      this.openModal(html, function (box) {
        box.querySelector('#pl-save').onclick = function () {
          var name = box.querySelector('#pl-name').value.trim() || 'Playlist';
          var url = box.querySelector('#pl-url').value.trim();
          if (!url) return;
          var np = {
            id: M.generateUuid(), name: name, url: url, isSelected: true,
            channelCount: 0, enabled: true, autoUpdateInterval: 'On launch', lastUpdatedTime: 0, playlistType: 'M3U'
          };
          self.playlists.push(np);
          Store.savePlaylists(self.playlists);
          self.closeModal();
          showToast(tr('Плейлист добавлен'));
          self.selectPlaylist(np.id);
        };
      });
    },

    openAddXtreamModal: function () {
      var self = this;
      var tr = global.tr;
      var html = '<div class="modal-title">' + tr('Добавить Xtream Codes') + '</div>' +
        '<div class="form-field"><label>' + tr('Название') + '</label><input class="form-input focusable" id="xt-name" placeholder="Xtream"></div>' +
        '<div class="form-field"><label>' + tr('Сервер Xtream') + '</label><input class="form-input focusable" id="xt-srv" placeholder="http://server:8080"></div>' +
        '<div class="form-field"><label>' + tr('Логин') + '</label><input class="form-input focusable" id="xt-user"></div>' +
        '<div class="form-field"><label>' + tr('Пароль') + '</label><input class="form-input focusable" type="password" id="xt-pass"></div>' +
        '<div class="modal-actions">' +
          '<button class="pill-btn focusable" data-close-modal="1">' + tr('Отмена') + '</button>' +
          '<button class="pill-btn primary focusable" id="xt-save">' + tr('Добавить') + '</button>' +
        '</div>';
      this.openModal(html, function (box) {
        box.querySelector('#xt-save').onclick = function () {
          var name = box.querySelector('#xt-name').value.trim() || 'Xtream IPTV';
          var srv = box.querySelector('#xt-srv').value.trim();
          var usr = box.querySelector('#xt-user').value.trim();
          var pwd = box.querySelector('#xt-pass').value.trim();
          if (!srv || !usr || !pwd) return;
          var url = M.buildXtreamM3uUrl(srv, usr, pwd, 'm3u8');
          var np = {
            id: M.generateUuid(), name: name, url: url, isSelected: true,
            channelCount: 0, enabled: true, autoUpdateInterval: 'On launch', lastUpdatedTime: 0,
            playlistType: 'Xtream', xtreamServer: srv, xtreamUsername: usr, xtreamPassword: pwd, xtreamOutput: 'm3u8'
          };
          self.playlists.push(np);
          Store.savePlaylists(self.playlists);
          self.closeModal();
          showToast(tr('Плейлист добавлен'));
          self.selectPlaylist(np.id);
        };
      });
    },

    openAddEpgModal: function () {
      var self = this;
      var tr = global.tr;
      var html = '<div class="modal-title">' + tr('Добавить EPG') + '</div>' +
        '<div class="form-field"><label>' + tr('Название') + '</label><input class="form-input focusable" id="epg-name" placeholder="XMLTV"></div>' +
        '<div class="form-field"><label>' + tr('URL адрес') + '</label><input class="form-input focusable" id="epg-url" placeholder="https://example.com/epg.xml.gz"></div>' +
        '<div class="modal-actions">' +
          '<button class="pill-btn focusable" data-close-modal="1">' + tr('Отмена') + '</button>' +
          '<button class="pill-btn primary focusable" id="epg-save">' + tr('Добавить') + '</button>' +
        '</div>';
      this.openModal(html, function (box) {
        box.querySelector('#epg-save').onclick = function () {
          var name = box.querySelector('#epg-name').value.trim() || 'EPG Source';
          var url = box.querySelector('#epg-url').value.trim();
          if (!url) return;
          self.epgSources.push({ id: M.generateUuid(), name: name, url: url, enabled: true, autoUpdateInterval: 'On launch', lastUpdatedTime: 0, timeOffsetHours: 0 });
          Store.saveEpgSources(self.epgSources);
          self.closeModal();
          self.refreshAllEpg();
        };
      });
    },

    openChannelMenu: function (ch) {
      var self = this;
      var tr = global.tr;
      var fav = this.isFavorite(ch.url);
      var pin = this.isPinned(ch.url);
      var lock = this.isChannelLocked(ch.url);
      var html = '<div class="modal-title">' + esc(ch.name) + '</div><div class="menu-list">' +
        '<button class="menu-item-btn focusable" data-cm="fav">' + Icons.svg('star', 18) + ' ' + tr(fav ? 'Удалить из избранного' : 'Добавить в избранное') + '</button>' +
        '<button class="menu-item-btn focusable" data-cm="pin">' + Icons.svg('pin', 18) + ' ' + tr(pin ? 'Открепить канал' : 'Закрепить канал вверху') + '</button>' +
        '<button class="menu-item-btn focusable" data-cm="lock">' + Icons.svg('lock', 18) + ' ' + tr(lock ? 'Разблокировать канал' : 'Заблокировать канал') + '</button>' +
        '<button class="menu-item-btn focusable" data-cm="epg">' + Icons.svg('history', 18) + ' ' + tr('Телепрограмма и архив') + '</button>' +
        '<button class="menu-item-btn focusable" data-cm="hide">' + Icons.svg('trash', 18) + ' ' + tr('Скрыть канал') + '</button>' +
      '</div><div class="modal-actions"><button class="pill-btn focusable" data-close-modal="1">' + tr('Закрыть') + '</button></div>';

      this.openModal(html, function (box) {
        box.querySelectorAll('[data-cm]').forEach(function (b) {
          b.onclick = function () {
            var a = b.getAttribute('data-cm');
            if (a === 'fav') { self.toggleFavorite(ch.url); self.closeModal(); self.renderMain(); }
            else if (a === 'pin') { self.togglePin(ch.url); self.closeModal(); self.renderMain(); }
            else if (a === 'lock') {
              if (lock) { delete self.lockedChannels[ch.url]; Store.saveLockedChannels(self.lockedChannels); self.closeModal(); self.renderMain(); }
              else {
                self.lockedChannels[ch.url] = self.settings.parental_pin || '0000';
                Store.saveLockedChannels(self.lockedChannels);
                self.closeModal();
                self.renderMain();
              }
            } else if (a === 'epg') { self.openEpgScheduleModal(ch); }
            else if (a === 'hide') { self.hideChannel(ch.url); self.closeModal(); self.renderMain(); }
          };
        });
      });
    },

    openFolderMenu: function (folderName) {
      var self = this;
      var tr = global.tr;
      var locked = this.isFolderLocked(folderName);
      var html = '<div class="modal-title">' + esc(this.getCatDisplayName(folderName)) + '</div><div class="menu-list">' +
        '<button class="menu-item-btn focusable" data-fm="lock">' + Icons.svg('lock', 18) + ' ' + tr(locked ? 'Разблокировать папку' : 'Заблокировать папку') + '</button>' +
        (folderName !== 'All' && folderName !== 'Favorites' && folderName !== 'Recent'
          ? '<button class="menu-item-btn focusable" data-fm="hide">' + Icons.svg('trash', 18) + ' ' + tr('Скрыть категорию') + '</button>' : '') +
      '</div><div class="modal-actions"><button class="pill-btn focusable" data-close-modal="1">' + tr('Закрыть') + '</button></div>';
      this.openModal(html, function (box) {
        box.querySelectorAll('[data-fm]').forEach(function (b) {
          b.onclick = function () {
            var a = b.getAttribute('data-fm');
            if (a === 'lock') {
              if (locked) delete self.lockedFolders[folderName];
              else self.lockedFolders[folderName] = self.settings.parental_pin || '0000';
              Store.saveLockedFolders(self.lockedFolders);
            } else if (a === 'hide') self.hideCategory(folderName);
            self.closeModal();
            self.renderMain();
          };
        });
      });
    },

    openEpgScheduleModal: function (ch, selectedDayKey) {
      var self = this;
      var tr = global.tr;
      var allProgs = this.getProgramsForChannel(ch);
      var now = Date.now();
      var todayCal = new Date(now);
      todayCal.setHours(0, 0, 0, 0);
      var todayKey = todayCal.getTime();

      // Bucket programs by local calendar day (v6.6 EpgScheduleDialog style)
      var bucketsMap = {};
      var dayKeys = [];
      for (var i = 0; i < allProgs.length; i++) {
        var p = allProgs[i];
        var d = new Date(p.startTime);
        d.setHours(0, 0, 0, 0);
        var dk = d.getTime();
        if (!bucketsMap[dk]) {
          bucketsMap[dk] = [];
          dayKeys.push(dk);
        }
        bucketsMap[dk].push(p);
      }
      dayKeys.sort(function (a, b) { return a - b; });

      var activeDay = selectedDayKey;
      if (activeDay === undefined || !bucketsMap[activeDay]) {
        activeDay = bucketsMap[todayKey] ? todayKey : (dayKeys.length ? dayKeys[0] : todayKey);
      }

      function dayLabel(dk) {
        var diff = Math.round((dk - todayKey) / 86400000);
        var ds = M.formatDateDDMM(dk);
        if (diff === -1) return tr('Вчера') + ', ' + ds;
        if (diff === 0) return tr('Сегодня') + ', ' + ds;
        if (diff === 1) return tr('Завтра') + ', ' + ds;
        return ds;
      }

      var tabsHtml = '';
      if (dayKeys.length > 1) {
        tabsHtml = '<div style="display:flex;flex-wrap:wrap;margin-bottom:12px;">' +
          dayKeys.map(function (dk) {
            var isAct = dk === activeDay;
            return '<button class="pill-btn focusable' + (isAct ? ' active' : '') + '" data-epg-day="' + dk + '" style="margin-right:8px;margin-bottom:6px;padding:6px 14px;font-size:0.86em;">' + esc(dayLabel(dk)) + '</button>';
          }).join('') + '</div>';
      }

      var progs = (bucketsMap[activeDay] || []).slice(0, 80);
      var html = '<div class="modal-title">' + esc(ch.name) + ' — EPG</div>' +
        tabsHtml +
        (progs.length
          ? '<div class="menu-list" style="max-height:390px;overflow-y:auto;">' + progs.map(function (p, idx) {
              var isLive = p.startTime <= now && now < p.endTime;
              var isFuture = p.startTime > now;
              var hasRem = isFuture && self.hasReminder(ch.url, p.title, p.startTime);
              var timeCol = isLive ? '#EF5350' : 'var(--primary)';
              return '<div class="menu-item-btn" style="display:flex;justify-content:space-between;align-items:center;' + (isLive ? 'border:1px solid rgba(239,83,80,0.65);' : '') + '">' +
                '<div style="flex:1;min-width:0;padding-right:10px;">' +
                  '<div style="color:' + timeCol + ';font-size:0.84em;font-weight:800;">' +
                    (isLive ? '● LIVE · ' : '') + M.formatTimeHHMM(p.startTime) + '–' + M.formatTimeHHMM(p.endTime) +
                  '</div>' +
                  '<div style="white-space:normal;">' + esc(p.title) + '</div>' +
                '</div>' +
                (isFuture
                  ? '<button class="pill-btn focusable' + (hasRem ? ' active' : '') + '" data-rem-idx="' + idx + '" style="padding:6px 12px;font-size:0.8em;flex-shrink:0;">' +
                    (hasRem ? '🔔 ' + tr('Убрать') : '🔔 ' + tr('Напомнить')) + '</button>'
                  : '') +
              '</div>';
            }).join('') + '</div>'
          : '<p style="color:var(--text-muted);">' + tr('Нет информации о программе') + '</p>') +
        '<div class="modal-actions"><button class="pill-btn focusable" data-close-modal="1">' + tr('Закрыть') + '</button></div>';

      this.openModal(html, function (box) {
        box.querySelectorAll('[data-epg-day]').forEach(function (b) {
          b.onclick = function () {
            self.openEpgScheduleModal(ch, parseInt(b.getAttribute('data-epg-day'), 10));
          };
        });
        box.querySelectorAll('[data-rem-idx]').forEach(function (b) {
          b.onclick = function () {
            var p = progs[parseInt(b.getAttribute('data-rem-idx'), 10)];
            if (p) {
              self.toggleReminder(ch, p);
              self.openEpgScheduleModal(ch, activeDay);
            }
          };
        });
      });
    },

    getReminderKey: function (channelUrl, title, startTime) {
      return String(channelUrl || '') + '|' + String(title || '') + '|' + String(startTime || 0);
    },

    hasReminder: function (channelUrl, title, startTime) {
      var list = this.reminders || [];
      var key = this.getReminderKey(channelUrl, title, startTime);
      for (var i = 0; i < list.length; i++) {
        if (list[i].key === key) return true;
      }
      return false;
    },

    toggleReminder: function (ch, prog) {
      var list = this.reminders || [];
      var key = this.getReminderKey(ch.url, prog.title, prog.startTime);
      var idx = -1;
      for (var i = 0; i < list.length; i++) {
        if (list[i].key === key) { idx = i; break; }
      }
      if (idx !== -1) {
        list.splice(idx, 1);
        this.reminders = list;
        Store.saveReminders(list);
        this.showToast(global.tr('Напоминание отменено'));
      } else {
        list.push({
          key: key,
          channelUrl: ch.url,
          channelName: ch.name,
          title: prog.title,
          startTime: prog.startTime
        });
        this.reminders = list;
        Store.saveReminders(list);
        this.showToast(global.tr('Напоминание установлено') + ': ' + prog.title);
      }
    },

    startReminderTimer: function () {
      var self = this;
      if (this.reminderTimer) return;
      this.reminderTimer = setInterval(function () {
        var list = self.reminders || [];
        if (!list.length) return;
        var now = Date.now();
        var due = null;
        var remaining = [];
        for (var i = 0; i < list.length; i++) {
          var r = list[i];
          // Trigger 5 minutes before start (ignore stale reminders older than 15 min past start)
          if (now >= (r.startTime - 300000)) {
            if (!due && now <= (r.startTime + 900000)) due = r;
          } else {
            remaining.push(r);
          }
        }
        if (remaining.length !== list.length) {
          self.reminders = remaining;
          Store.saveReminders(remaining);
        }
        if (due) {
          var html = '<div class="modal-title">🔔 ' + global.tr('Скоро начнётся') + '</div>' +
            '<p style="font-size:1.05em;font-weight:700;margin-bottom:6px;">' + esc(due.title) + '</p>' +
            '<p style="color:var(--text-muted);">' + esc(due.channelName) + ' · ' + M.formatTimeHHMM(due.startTime) + '</p>' +
            '<div class="modal-actions">' +
              '<button class="pill-btn active focusable" id="rem-watch-btn">' + global.tr('Смотреть') + '</button>' +
              '<button class="pill-btn focusable" data-close-modal="1">' + global.tr('Закрыть') + '</button>' +
            '</div>';
          self.openModal(html, function (box) {
            var wb = box.querySelector('#rem-watch-btn');
            if (wb) {
              wb.onclick = function () {
                self.closeModal();
                var target = self.channels.find(function (c) { return c.url === due.channelUrl; });
                if (target) global.OpenIPTVPlayer.openChannel(target);
              };
            }
          });
        }
      }, 15000);
    },

    openEpgSearchModal: function () {
      var self = this;
      var tr = global.tr;
      var html = '<div class="modal-title">' + tr('Поиск по телепрограмме') + '</div>' +
        '<input class="form-input focusable" id="epg-q-inp" placeholder="' + tr('Поиск…') + '">' +
        '<div class="menu-list" id="epg-q-results" style="max-height:340px;overflow-y:auto;"></div>' +
        '<div class="modal-actions"><button class="pill-btn focusable" data-close-modal="1">' + tr('Закрыть') + '</button></div>';
      this.openModal(html, function (box) {
        var inp = box.querySelector('#epg-q-inp');
        var resEl = box.querySelector('#epg-q-results');
        inp.oninput = function () {
          var q = inp.value.trim().toLowerCase();
          if (q.length < 2) { resEl.innerHTML = ''; return; }
          var hits = self.epgPrograms.filter(function (p) { return p.title.toLowerCase().indexOf(q) !== -1; }).slice(0, 40);
          resEl.innerHTML = hits.map(function (p) {
            return '<div class="menu-item-btn" style="flex-direction:column;align-items:flex-start;">' +
              '<div style="color:var(--primary);font-size:0.82em;font-weight:800;">' + M.formatDateDDMM(p.startTime) + ' ' + M.formatTimeHHMM(p.startTime) + ' · ' + esc(p.channelId) + '</div>' +
              '<div>' + esc(p.title) + '</div></div>';
          }).join('') || '<p style="color:var(--text-muted);">' + tr('Ничего не найдено') + '</p>';
        };
      });
    },

    openOnboardingModal: function () {
      var self = this;
      var tr = global.tr;
      var isEn = global.I18n.isEnglish();
      var html = '<div style="display:flex;align-items:center;margin-bottom:6px;">' +
        '<img src="assets/logo.png" style="width:48px;height:48px;border-radius:12px;margin-right:14px;" onerror="this.style.display=\'none\'">' +
        '<div class="modal-title">' + tr('Выберите страну') + '</div></div>' +
        '<p style="color:var(--text-muted);">' + tr('Подберите стартовый плейлист для быстрого запуска OpenIPTV') + '</p>' +
        '<div class="countries-grid">' + M.AVAILABLE_COUNTRIES.map(function (c) {
          return '<button class="country-card focusable card-focus-scale" data-cc="' + c.code + '">' +
            '<span style="font-size:1.5em;">' + c.flag + '</span><span>' + esc(isEn ? c.nameEn : c.nameRu) + '</span></button>';
        }).join('') + '</div>' +
        '<div class="modal-actions"><button class="pill-btn focusable" id="onb-skip">' + tr('Пропустить') + '</button></div>';
      this.openModal(html, function (box) {
        box.querySelectorAll('[data-cc]').forEach(function (b) {
          b.onclick = function () {
            var code = b.getAttribute('data-cc');
            var c = M.AVAILABLE_COUNTRIES.find(function (x) { return x.code === code; });
            self.settings.onboarding_country_selected = true;
            self.settings.selected_country_code = code;
            Store.saveSettings(self.settings);
            self.closeModal();
            if (c) {
              var existing = self.playlists.find(function (p) { return p.url === c.playlistUrl || p.id === 'country-' + c.code; });
              if (existing) self.selectPlaylist(existing.id);
              else {
                var np = { id: 'country-' + c.code, name: c.flag + ' ' + c.nameRu, url: c.playlistUrl, isSelected: true, channelCount: 0, enabled: true, autoUpdateInterval: 'On launch', lastUpdatedTime: 0, playlistType: 'M3U' };
                self.playlists.push(np);
                Store.savePlaylists(self.playlists);
                self.selectPlaylist(np.id);
              }
            }
          };
        });
        box.querySelector('#onb-skip').onclick = function () {
          self.settings.onboarding_country_selected = true;
          Store.saveSettings(self.settings);
          self.closeModal();
        };
      });
    },

    /* ==================== Backup ==================== */
    exportBackupDownload: function () {
      var json = JSON.stringify(Store.exportBackup(), null, 2);
      var blob = new Blob([json], { type: 'application/json' });
      var a = document.createElement('a');
      a.href = URL.createObjectURL(blob);
      a.download = 'openiptv-backup.json';
      a.click();
      setTimeout(function () { URL.revokeObjectURL(a.href); }, 1000);
    },
    exportBackupCopy: function () {
      var json = JSON.stringify(Store.exportBackup(), null, 2);
      if (navigator.clipboard && navigator.clipboard.writeText) {
        navigator.clipboard.writeText(json).then(function () { showToast(global.tr('Резервная копия скопирована в буфер обмена!')); });
      } else {
        this.openImportBackupPasteModal(json);
      }
    },
    openImportBackupPasteModal: function (prefill) {
      var self = this;
      var tr = global.tr;
      var html = '<div class="modal-title">' + tr('Импорт настроек (JSON)') + '</div>' +
        '<textarea class="form-textarea focusable" id="backup-ta">' + esc(prefill || '') + '</textarea>' +
        '<div class="modal-actions">' +
          '<button class="pill-btn focusable" data-close-modal="1">' + tr('Отмена') + '</button>' +
          '<button class="pill-btn primary focusable" id="backup-imp-btn">' + tr('Сохранить') + '</button>' +
        '</div>';
      this.openModal(html, function (box) {
        box.querySelector('#backup-imp-btn').onclick = function () {
          try {
            Store.importBackup(JSON.parse(box.querySelector('#backup-ta').value));
            showToast(tr('Настройки успешно импортированы'));
            location.reload();
          } catch (e) {
            showToast(tr('Ошибка импорта файла резервной копии'));
          }
        };
      });
    },

    /* ==================== Integrated Portals (YouTube / RuTube / Browser / MSX) ==================== */
    openExternalApp: function (appId, fallbackUrl) {
      var self = this;
      if (global.webOS && global.webOS.service) {
        try {
          global.webOS.service.request('luna://com.webos.applicationManager', {
            method: 'launch',
            parameters: fallbackUrl ? { id: appId, params: { target: fallbackUrl } } : { id: appId },
            onFailure: function () {
              if (fallbackUrl) self.openExternalUrl(fallbackUrl);
            }
          });
          return;
        } catch (e) {}
      }
      if (fallbackUrl) this.openExternalUrl(fallbackUrl);
    },
    openPortal: function (mode, url, title) {
      this.portalState = { mode: mode, url: url, title: title, useIframe: false };
      this.setScreen('portal');
    },
    parseYouTubeEmbedUrl: function (raw) {
      var m = String(raw || '').match(/(?:youtube\.com\/(?:watch\?v=|embed\/|shorts\/)|youtu\.be\/)([A-Za-z0-9_-]{11})/);
      return m ? 'https://www.youtube.com/embed/' + m[1] + '?autoplay=1&rel=0' : null;
    },
    parseRuTubeEmbedUrl: function (raw) {
      var m = String(raw || '').match(/rutube\.ru\/(?:video|play\/embed)\/([a-f0-9]{20,40})/i);
      return m ? 'https://rutube.ru/play/embed/' + m[1] : null;
    },
    renderPortal: function () {
      var self = this;
      var tr = global.tr;
      var ic = Icons.svg;
      var hdr = document.getElementById('portal-header');
      var notice = document.getElementById('portal-notice');
      var content = document.getElementById('portal-content');
      var ps = this.portalState;

      var placeholder = ps.mode === 'youtube'
        ? 'https://www.youtube.com/watch?v=... '
        : (ps.mode === 'rutube' ? 'https://rutube.ru/video/... ' : 'https://...');

      hdr.innerHTML =
        '<button class="icon-btn focusable" id="portal-back">' + ic('arrowBack', 26) + '</button>' +
        '<strong style="white-space:nowrap;font-size:1.25em;">' + esc(ps.title) + '</strong>' +
        '<input class="portal-input focusable" id="portal-url-inp" placeholder="' + escAttr(placeholder) + '" value="' + esc(ps.url) + '">' +
        '<button class="pill-btn primary focusable" id="portal-go">' + tr('Открыть') + '</button>' +
        '<button class="pill-btn focusable" id="portal-ext">' + ic('external', 18) + ' ' + tr('Открыть в браузере webOS') + '</button>';

      document.getElementById('portal-back').onclick = function () { self.setScreen('main'); };
      document.getElementById('portal-ext').onclick = function () { self.openExternalUrl(ps.url); };
      document.getElementById('portal-go').onclick = function () {
        var raw = document.getElementById('portal-url-inp').value.trim();
        if (!raw) return;
        var ytEmbed = self.parseYouTubeEmbedUrl(raw);
        var rtEmbed = self.parseRuTubeEmbedUrl(raw);
        if (ytEmbed) {
          self.portalState.url = raw;
          self.portalState.embedUrl = ytEmbed;
          self.portalState.useIframe = true;
          self.renderPortal();
          return;
        }
        if (rtEmbed) {
          self.portalState.url = raw;
          self.portalState.embedUrl = rtEmbed;
          self.portalState.useIframe = true;
          self.renderPortal();
          return;
        }
        var u = /^https?:\/\//i.test(raw) ? raw : ('https://' + raw);
        self.portalState.url = u;
        self.portalState.embedUrl = null;
        if (ps.mode === 'msx') {
          self.portalState.useIframe = false;
          self.renderPortal();
        } else {
          // Non-embeddable web pages open cleanly in native webOS Browser instead of black screen
          self.openExternalUrl(u);
        }
      };

      // If user supplied a direct embeddable video URL (YouTube/RuTube), play it inside the iframe!
      if (ps.useIframe && ps.embedUrl) {
        notice.textContent = global.I18n.isEnglish()
          ? 'Embedded video player active. Press "Open in webOS Browser" if blocked.'
          : 'Встроенный видеоплеер активен. Если видео не грузится, нажмите «Открыть в браузере webOS».';
        content.innerHTML = '<iframe class="portal-iframe" src="' + escAttr(ps.embedUrl) + '" allowfullscreen allow="autoplay; encrypted-media; fullscreen"></iframe>';
        return;
      }

      if (ps.mode === 'youtube') {
        notice.textContent = global.I18n.isEnglish()
          ? 'YouTube blocks main-page iframe embedding (black screen). Launch the native LG YouTube app, open in webOS Browser, or paste a video link above.'
          : 'YouTube запрещает показ главной страницы внутри фрейма (поэтому был чёрный экран). Запустите приложение YouTube на ТВ, откройте в браузере webOS или вставьте ссылку на видео выше.';
        content.innerHTML =
          '<div class="portal-hub">' +
            '<div class="portal-hero-card glass-surface">' +
              '<div style="color:#ff2b2b;margin-bottom:14px;">' + ic('youtube', 72) + '</div>' +
              '<h2>YouTube</h2>' +
              '<p>' + (global.I18n.isEnglish() ? 'Paste any youtube.com/watch?v=... or youtu.be/... link above to play right inside OpenIPTV, or launch YouTube directly:' : 'Вставьте любую ссылку youtube.com/watch?v=... или youtu.be/... в поле выше для просмотра прямо в OpenIPTV, либо откройте YouTube:') + '</p>' +
              '<div class="chips-wrap" style="justify-content:center;margin-top:18px;">' +
                '<button class="pill-btn primary focusable" id="yt-launch-tv">' + ic('play', 20) + ' ' + (global.I18n.isEnglish() ? 'Launch YouTube TV App' : 'Запустить YouTube на LG TV') + '</button>' +
                '<button class="pill-btn focusable" id="yt-open-web">' + ic('external', 20) + ' ' + tr('Открыть в браузере webOS') + '</button>' +
              '</div>' +
            '</div>' +
          '</div>';
        document.getElementById('yt-launch-tv').onclick = function () { self.openExternalApp('youtube.leanback.v4', 'https://www.youtube.com/tv'); };
        document.getElementById('yt-open-web').onclick = function () { self.openExternalUrl('https://m.youtube.com'); };
        return;
      }

      if (ps.mode === 'rutube') {
        notice.textContent = global.I18n.isEnglish()
          ? 'RuTube blocks main-page iframe embedding. Paste a rutube.ru/video/... link above to play embedded, or open RuTube in webOS Browser.'
          : 'RuTube запрещает показ главной страницы внутри фрейма (поэтому был чёрный экран). Вставьте ссылку rutube.ru/video/... выше для встроенного просмотра или откройте в браузере webOS.';
        content.innerHTML =
          '<div class="portal-hub">' +
            '<div class="portal-hero-card glass-surface">' +
              '<div style="color:#00a2e8;margin-bottom:14px;">' + ic('rutube', 72) + '</div>' +
              '<h2>RuTube</h2>' +
              '<p>' + (global.I18n.isEnglish() ? 'Paste any rutube.ru/video/<ID> link above to watch inside OpenIPTV, or open RuTube directly:' : 'Вставьте любую ссылку rutube.ru/video/... в поле выше для просмотра прямо в OpenIPTV, либо откройте RuTube:') + '</p>' +
              '<div class="chips-wrap" style="justify-content:center;margin-top:18px;">' +
                '<button class="pill-btn primary focusable" id="rt-open-web">' + ic('external', 20) + ' ' + tr('Открыть в браузере webOS') + '</button>' +
              '</div>' +
            '</div>' +
          '</div>';
        document.getElementById('rt-open-web').onclick = function () { self.openExternalUrl('https://rutube.ru'); };
        return;
      }

      if (ps.mode === 'browser') {
        notice.textContent = global.I18n.isEnglish()
          ? 'Most modern sites (Google, YouTube, RuTube) block iframe embedding. Choose a bookmark to open cleanly in the LG webOS Browser:'
          : 'Большинство сайтов (Google, YouTube, RuTube) запрещают встраивание в iframe. Выберите закладку или введите адрес — он откроется в браузере LG webOS:';
        var bookmarks = [
          { name: 'Google', url: 'https://www.google.com', icon: 'search', color: '#4285f4' },
          { name: 'Яндекс', url: 'https://ya.ru', icon: 'globe', color: '#fc3f1d' },
          { name: 'YouTube', url: 'https://m.youtube.com', icon: 'youtube', color: '#ff2b2b' },
          { name: 'RuTube', url: 'https://rutube.ru', icon: 'rutube', color: '#00a2e8' },
          { name: 'VK Видео', url: 'https://vkvideo.ru', icon: 'play', color: '#0077ff' },
          { name: 'Wikipedia', url: 'https://ru.wikipedia.org', icon: 'edu', color: '#cbd5e1' },
          { name: 'DuckDuckGo', url: 'https://duckduckgo.com', icon: 'search', color: '#de5833' },
          { name: 'Media Station X', url: self.settings.msx_start_url || 'http://msx.benzac.de', icon: 'tv', color: '#ffb300' }
        ];
        content.innerHTML =
          '<div class="msx-grid">' + bookmarks.map(function (b, i) {
            return '<button class="folder-card glass-surface focusable card-focus-scale" data-bm-idx="' + i + '">' +
              '<div class="folder-visual" style="color:' + b.color + ';">' + ic(b.icon, 46) + '</div>' +
              '<div class="folder-title">' + esc(b.name) + '</div>' +
              '<div class="folder-count">' + esc(b.url.replace(/^https?:\/\//, '')) + '</div>' +
            '</button>';
          }).join('') + '</div>';
        content.querySelectorAll('[data-bm-idx]').forEach(function (btn) {
          btn.onclick = function () {
            var bm = bookmarks[parseInt(btn.getAttribute('data-bm-idx'), 10)];
            self.openExternalUrl(bm.url);
          };
        });
        return;
      }

      if (ps.mode === 'msx') {
        notice.textContent = global.I18n.isEnglish()
          ? 'Media Station X portal loader. If a portal page is blank inside the app, press "Open in webOS Browser".'
          : 'Загрузчик порталов Media Station X. Если портал отображается пустым, нажмите «Открыть в браузере webOS».';
        content.innerHTML = '<div class="empty-state"><div class="expressive-spinner"></div><div>' + tr('Загрузка MSX портала...') + '</div></div>';
        fetch(withCorsProxy(ps.url, this.settings.cors_proxy))
          .then(function (r) { return r.text(); })
          .then(function (txt) {
            var json = JSON.parse(txt);
            var arr = json.items || json.content || [];
            if (!arr.length) throw new Error('empty');
            content.innerHTML = '<div class="msx-grid">' + arr.map(function (it, i) {
              var name = it.title || it.name || ('App ' + (i + 1));
              var link = it.action || it.link || it.url || '';
              return '<button class="folder-card glass-surface focusable card-focus-scale" data-msx-url="' + escAttr(link) + '">' +
                '<div class="folder-visual">' + ic('tv', 46) + '</div>' +
                '<div class="folder-title">' + esc(name) + '</div></button>';
            }).join('') + '</div>';
            content.querySelectorAll('[data-msx-url]').forEach(function (b) {
              b.onclick = function () { self.openExternalUrl(b.getAttribute('data-msx-url')); };
            });
          })
          .catch(function () {
            content.innerHTML =
              '<div class="portal-hub">' +
                '<div class="portal-hero-card glass-surface">' +
                  '<div style="color:#ffb300;margin-bottom:14px;">' + ic('tv', 72) + '</div>' +
                  '<h2>Media Station X</h2>' +
                  '<p>' + esc(ps.url) + '</p>' +
                  '<div class="chips-wrap" style="justify-content:center;margin-top:18px;">' +
                    '<button class="pill-btn primary focusable" id="msx-open-web">' + ic('external', 20) + ' ' + tr('Открыть в браузере webOS') + '</button>' +
                  '</div>' +
                '</div>' +
              '</div>';
            document.getElementById('msx-open-web').onclick = function () { self.openExternalUrl(ps.url); };
          });
      }
    },

    /* ==================== Spatial D-Pad & LG webOS Remote Navigation ==================== */
    moveSpatialFocus: function (dir) {
      var scope = this.isModalOpen()
        ? document.getElementById('modal-box')
        : (this.activeScreen === 'player'
            ? (global.OpenIPTVPlayer.isDrawerOpen() ? document.getElementById('quick-channel-drawer') : document.getElementById('player-hud'))
            : document.getElementById('app'));
      if (!scope) return;
      var items = Array.prototype.slice.call(scope.querySelectorAll('.focusable')).filter(function (el) {
        return el.offsetParent !== null && !el.disabled;
      });
      if (!items.length) return;
      var cur = document.activeElement;
      if (!cur || items.indexOf(cur) === -1) { items[0].focus(); return; }
      var cr = cur.getBoundingClientRect();
      var cx = cr.left + cr.width / 2;
      var cy = cr.top + cr.height / 2;
      var best = null;
      var bestScore = Infinity;

      for (var i = 0; i < items.length; i++) {
        var el = items[i];
        if (el === cur) continue;
        var r = el.getBoundingClientRect();
        var tx = r.left + r.width / 2;
        var ty = r.top + r.height / 2;
        var dx = tx - cx;
        var dy = ty - cy;
        if (dir === 'left' && dx >= -4) continue;
        if (dir === 'right' && dx <= 4) continue;
        if (dir === 'up' && dy >= -4) continue;
        if (dir === 'down' && dy <= 4) continue;
        var primary = (dir === 'left' || dir === 'right') ? Math.abs(dx) : Math.abs(dy);
        var ortho = (dir === 'left' || dir === 'right') ? Math.abs(dy) : Math.abs(dx);
        var score = primary + ortho * 2.2;
        if (score < bestScore) { bestScore = score; best = el; }
      }
      if (best) {
        best.focus();
        if (best.scrollIntoView) {
          try { best.scrollIntoView({ block: 'nearest', inline: 'nearest' }); }
          catch (e) { best.scrollIntoView(false); }
        }
      }
    },

    handleGlobalBack: function () {
      if (this.isModalOpen()) { this.closeModal(); return; }
      if (this.activeScreen === 'player') { global.OpenIPTVPlayer.handleBack(); return; }
      if (this.activeScreen === 'settings') { global.OpenIPTVSettings.handleBack(this); return; }
      if (this.activeScreen === 'portal') { this.setScreen('main'); return; }
      if (this.searchOpen) { this.toggleSearch(); return; }
      if (this.settings.category_display_mode === 'Folders' && this.selectedFolder) {
        this.selectedFolder = null;
        this.renderMain();
        return;
      }
      var res = M.BackExitPolicy.onBack(this.settings.back_behavior, Date.now(), this.backExitState);
      this.backExitState = res.state;
      if (res.action === 'PROMPT') showToast(global.tr('Нажмите «Назад» ещё раз для выхода'));
      else if (res.action === 'EXIT' && global.webOS && global.webOS.platformBack) global.webOS.platformBack();
    },

    bindEvents: function () {
      var self = this;

      var sInp = document.getElementById('main-search-input');
      if (sInp) sInp.oninput = function () { self.searchQuery = sInp.value; self.renderMain(); };
      var sClr = document.getElementById('main-search-clear');
      if (sClr) sClr.onclick = function () { sInp.value = ''; self.searchQuery = ''; self.toggleSearch(); };

      var plFile = document.getElementById('playlist-file-input');
      if (plFile) plFile.onchange = function (ev) {
        var f = ev.target.files && ev.target.files[0];
        if (!f) return;
        var reader = new FileReader();
        reader.onload = function () {
          var parsed = global.M3uParser.parseWithEpg(String(reader.result || ''));
          if (!parsed.channels.length) { showToast('No channels found'); return; }
          var np = { id: M.generateUuid(), name: f.name, url: 'local:' + f.name, isSelected: true, channelCount: parsed.channels.length, enabled: true, autoUpdateInterval: 'Off', lastUpdatedTime: Date.now(), playlistType: 'M3U' };
          self.playlists.forEach(function (p) { p.isSelected = false; });
          self.playlists.push(np);
          Store.savePlaylists(self.playlists);
          self.channels = parsed.channels;
          Store.saveChannelsCache(np.id, parsed.channels);
          showToast(global.tr('Плейлист добавлен'));
          self.setScreen('main');
        };
        reader.readAsText(f);
        ev.target.value = '';
      };

      var bkFile = document.getElementById('backup-file-input');
      if (bkFile) bkFile.onchange = function (ev) {
        var f = ev.target.files && ev.target.files[0];
        if (!f) return;
        var reader = new FileReader();
        reader.onload = function () {
          try {
            Store.importBackup(JSON.parse(String(reader.result || '')));
            showToast(global.tr('Настройки успешно импортированы'));
            location.reload();
          } catch (e) { showToast(global.tr('Ошибка импорта файла резервной копии')); }
        };
        reader.readAsText(f);
        ev.target.value = '';
      };

      // Motion blur scroll handler
      var mc = document.getElementById('main-content');
      var scrollT = null;
      if (mc) mc.addEventListener('scroll', function () {
        if (!self.settings.motion_blur) return;
        mc.classList.add('scrolling');
        if (scrollT) clearTimeout(scrollT);
        scrollT = setTimeout(function () { mc.classList.remove('scrolling'); }, 140);
      });

      // Click outside modal closes it
      var mbd = document.getElementById('modal-backdrop');
      if (mbd) mbd.addEventListener('click', function (e) { if (e.target === mbd) self.closeModal(); });

      // Global LG webOS Remote / Keyboard handler
      document.addEventListener('keydown', function (e) {
        var kc = e.keyCode || e.which;
        var tag = (document.activeElement && document.activeElement.tagName || '').toLowerCase();
        var isTyping = tag === 'input' || tag === 'textarea' || tag === 'select';

        // Back keys: webOS Back (461), Escape (27)
        if (kc === 461 || kc === 27) {
          e.preventDefault();
          self.handleGlobalBack();
          return;
        }
        if (isTyping && kc !== 38 && kc !== 40) return;

        // Player-specific remote keys
        if (self.activeScreen === 'player' && !self.isModalOpen()) {
          if (kc === 427 || kc === 33) { e.preventDefault(); global.OpenIPTVPlayer.zap(1); return; } // CH+
          if (kc === 428 || kc === 34) { e.preventDefault(); global.OpenIPTVPlayer.zap(-1); return; } // CH-
          if (kc === 415 || kc === 19) { e.preventDefault(); global.OpenIPTVPlayer.handleAction('playpause'); return; }
          if (kc === 406) { e.preventDefault(); global.OpenIPTVPlayer.handleAction('fav'); return; } // Blue
          if (kc === 405) { e.preventDefault(); global.OpenIPTVPlayer.handleAction('archive'); return; } // Yellow
          if (kc >= 48 && kc <= 57) { global.OpenIPTVPlayer.handleNumericDigit(String(kc - 48)); return; }
          if (!global.OpenIPTVPlayer.isHudVisible() && !global.OpenIPTVPlayer.isDrawerOpen()) {
            if (kc === 38) { e.preventDefault(); global.OpenIPTVPlayer.zap(-1); return; }
            if (kc === 40) { e.preventDefault(); global.OpenIPTVPlayer.zap(1); return; }
            if (kc === 13) { e.preventDefault(); global.OpenIPTVPlayer.showHud(); return; }
          }
          if (global.OpenIPTVPlayer.isHudVisible()) global.OpenIPTVPlayer.showHud();
        }

        // Color buttons on Main Screen
        if (self.activeScreen === 'main' && !self.isModalOpen()) {
          if (kc === 403) { e.preventDefault(); self.toggleSearch(); return; } // Red
          if (kc === 404) { e.preventDefault(); self.refreshSelectedPlaylist(); self.refreshAllEpg(); return; } // Green
          if (kc === 406) { e.preventDefault(); self.setScreen('settings'); return; } // Blue
          if (kc === 405) { // Yellow -> context menu on focused card
            var el = document.activeElement;
            if (el && el.hasAttribute('data-ch-idx')) {
              e.preventDefault();
              var ch = self.getFilteredChannels()[parseInt(el.getAttribute('data-ch-idx'), 10)];
              if (ch) self.openChannelMenu(ch);
              return;
            }
          }
        }

        // D-Pad spatial arrows
        if (kc === 37) { e.preventDefault(); self.moveSpatialFocus('left'); }
        else if (kc === 38) { e.preventDefault(); self.moveSpatialFocus('up'); }
        else if (kc === 39) { e.preventDefault(); self.moveSpatialFocus('right'); }
        else if (kc === 40) { e.preventDefault(); self.moveSpatialFocus('down'); }
      });

      // Live clock tick
      setInterval(function () {
        var c = document.getElementById('bar-clock');
        if (c) c.textContent = M.formatTimeHHMM(Date.now());
        var pc = document.getElementById('player-clock');
        if (pc && self.activeScreen === 'player') pc.textContent = M.formatTimeHHMM(Date.now());
      }, 15000);
    },

    init: function () {
      var self = this;
      this.reminders = Store.getReminders();
      global.I18n.apply(this.settings.language);
      global.OpenIPTVEffects.applyTheme(this.settings);
      global.OpenIPTVPlayer.init(this);
      this.bindEvents();
      this.startReminderTimer();
      this.renderMain();

      // Load cached EPG + Channels first for instant startup
      Store.loadEpgCache().then(function (cache) {
        if (cache && cache.programs && cache.programs.length) {
          self.epgPrograms = cache.programs;
          self.epgChannelNames = cache.channelNames || {};
          self.epgChannelIcons = cache.channelIcons || {};
          self.epgIndex = global.EpgMatcher.buildIndex(cache.programs, self.epgChannelNames);
          self.renderMain();
        }
      });

      var pl = this.getSelectedPlaylist();
      if (pl) {
        Store.loadChannelsCache(pl.id).then(function (cached) {
          if (cached && cached.length) {
            self.channels = cached;
            self.renderMain();
            if (self.settings.auto_start_last && self.settings.last_channel_url) {
              var last = cached.find(function (c) { return c.url === self.settings.last_channel_url; });
              if (last) global.OpenIPTVPlayer.openChannel(last);
            }
          }
          if (M.shouldUpdate(pl.enabled, pl.lastUpdatedTime, pl.autoUpdateInterval, true)) {
            self.fetchPlaylist(pl, false);
          }
        });
      }

      if (this.epgSources.some(function (s) { return M.shouldUpdate(s.enabled, s.lastUpdatedTime, s.autoUpdateInterval, true); })) {
        this.refreshAllEpg();
      }

      // Fresh install starts clean (no pre-bundled IPTV playlists for LG Content Store QA)
    }
  };

  global.OpenIPTVApp = app;
  document.addEventListener('DOMContentLoaded', function () { app.init(); });
})(window);
