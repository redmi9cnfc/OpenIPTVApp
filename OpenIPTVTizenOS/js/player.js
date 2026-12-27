/* OpenIPTV TizenOS - Fullscreen Player Engine (Samsung AVPlay + HLS.js/HTML5 Fallback + Archive + HUD) */
(function (global) {
  'use strict';

  var hlsInstance = null;
  var hlsScriptLoading = null;
  var usingAVPlay = false;
  var avplayOpen = false;
  var suspendedUrl = null;
  var hudTimer = null;
  var numericTimer = null;
  var numericBuffer = '';
  var viewTimeInterval = null;
  var sleepTimerId = null;
  var currentChannel = null;
  var currentUrl = '';
  var archiveLiveUrl = null;
  var archiveLabel = '';
  var retryCount = 0;
  var audioCtx = null;
  var gainNode = null;
  var audioSource = null;
  var volumeBoost = 1.0;
  var playbackSpeed = 1.0;
  var appRef = null;

  function ensureHlsJs() {
    if (global.Hls) return Promise.resolve(global.Hls);
    if (hlsScriptLoading) return hlsScriptLoading;
    hlsScriptLoading = new Promise(function (resolve) {
      // Optional local bundle first (lib/hls.min.js), then CDN fallback for desktop browser tests
      var local = document.createElement('script');
      local.src = 'lib/hls.min.js';
      local.onload = function () { resolve(global.Hls || null); };
      local.onerror = function () {
        var cdn = document.createElement('script');
        cdn.src = 'https://cdn.jsdelivr.net/npm/hls.js@1.5.18/dist/hls.min.js';
        cdn.onload = function () { resolve(global.Hls || null); };
        cdn.onerror = function () { resolve(null); };
        document.head.appendChild(cdn);
      };
      document.head.appendChild(local);
    });
    return hlsScriptLoading;
  }

  function destroyHls() {
    if (hlsInstance) {
      try { hlsInstance.destroy(); } catch (e) {}
      hlsInstance = null;
    }
  }

  function getVideo() {
    return document.getElementById('player-video');
  }

  function setStatus(visible, text) {
    var el = document.getElementById('player-status');
    var tx = document.getElementById('player-status-text');
    if (!el || !tx) return;
    el.classList.toggle('visible', !!visible);
    tx.textContent = text || '';
  }

  function applyAspectRatio() {
    var v = getVideo();
    if (!v || !appRef) return;
    var mode = appRef.settings.aspect_ratio_mode || '16:9';
    v.classList.remove('ratio-fill', 'ratio-fit', 'ratio-16-9', 'ratio-4-3');
    if (mode === 'Fill') v.classList.add('ratio-fill');
    else if (mode === 'Fit') v.classList.add('ratio-fit');
    else if (mode === '4:3') v.classList.add('ratio-4-3');
    else v.classList.add('ratio-16-9');
    if (usingAVPlay && avplayOpen) applyAVPlayDisplayMode();
  }

  function applyVolumeBoost() {
    var v = getVideo();
    if (!v) return;
    try {
      if (volumeBoost <= 1.0 && !gainNode) return;
      if (!audioCtx) {
        var AC = global.AudioContext || global.webkitAudioContext;
        if (!AC) return;
        audioCtx = new AC();
        audioSource = audioCtx.createMediaElementSource(v);
        gainNode = audioCtx.createGain();
        audioSource.connect(gainNode);
        gainNode.connect(audioCtx.destination);
      }
      gainNode.gain.value = volumeBoost;
    } catch (e) {
      // Cross-origin streams may disallow Web Audio graph; fail silently
    }
  }

  function getAVPlayerObj() {
    return document.getElementById('av-player');
  }

  function hasAVPlay() {
    return !!(global.TizenPlatform && global.TizenPlatform.hasAVPlay && global.TizenPlatform.hasAVPlay());
  }

  function stopAVPlay() {
    if (!hasAVPlay()) return;
    if (avplayOpen || usingAVPlay) {
      try {
        var avp = global.webapis.avplay;
        var state = avp.getState();
        if (state && state !== 'NONE' && state !== 'IDLE') {
          try { avp.stop(); } catch (e1) {}
        }
        try { avp.close(); } catch (e2) {}
      } catch (e) {}
    }
    avplayOpen = false;
    usingAVPlay = false;
    var avObj = getAVPlayerObj();
    var v = getVideo();
    if (avObj) avObj.style.display = 'none';
    if (v) v.style.display = '';
  }

  function applyAVPlayDisplayMode() {
    if (!hasAVPlay() || !avplayOpen || !appRef) return;
    var mode = appRef.settings.aspect_ratio_mode || '16:9';
    var dm = 'PLAYER_DISPLAY_MODE_AUTO_ASPECT_RATIO';
    if (mode === 'Fill') dm = 'PLAYER_DISPLAY_MODE_FULL_SCREEN';
    else if (mode === 'Fit') dm = 'PLAYER_DISPLAY_MODE_LETTER_BOX';
    else if (mode === '4:3') dm = 'PLAYER_DISPLAY_MODE_DST_ROI';
    try {
      global.webapis.avplay.setDisplayMethod(dm);
    } catch (e) {
      try { global.webapis.avplay.setDisplayMethod('PLAYER_DISPLAY_MODE_FULL_SCREEN'); } catch (e2) {}
    }
  }

  function playWithAVPlay(url) {
    var avObj = getAVPlayerObj();
    var v = getVideo();
    if (!avObj || !hasAVPlay()) return false;
    try {
      stopAVPlay();
      destroyHls();
      if (v) {
        try { v.pause(); v.removeAttribute('src'); v.load(); } catch (ev) {}
        v.style.display = 'none';
      }
      avObj.style.display = 'block';
      document.getElementById('screen-player').style.background = 'transparent';

      var avp = global.webapis.avplay;
      avp.open(url);
      avplayOpen = true;
      usingAVPlay = true;

      var rectW = window.innerWidth || 1920;
      var rectH = window.innerHeight || 1080;
      avp.setDisplayRect(0, 0, rectW, rectH);
      applyAVPlayDisplayMode();

      var bufMode = appRef ? appRef.settings.buffering_level : 'Standard';
      try {
        if (typeof avp.setBufferingParam === 'function') {
          var initBuf = bufMode === 'High' ? 10 : (bufMode === 'Low' ? 2 : 5);
          avp.setBufferingParam('PLAYER_BUFFER_FOR_PLAY', 'PLAYER_BUFFER_SIZE_IN_SECOND', initBuf);
          avp.setBufferingParam('PLAYER_BUFFER_FOR_RESUME', 'PLAYER_BUFFER_SIZE_IN_SECOND', initBuf);
        }
      } catch (eb) {}

      avp.setListener({
        onbufferingstart: function () {
          setStatus(true, global.tr('Подключение к потоку…'));
        },
        onbufferingprogress: function () {},
        onbufferingcomplete: function () {
          setStatus(false, '');
          retryCount = 0;
          renderHud();
        },
        oncurrentplaytime: function () {},
        onevent: function () {},
        onerror: function () {
          if (currentUrl === url && appRef && appRef.activeScreen === 'player') {
            stopAVPlay();
            playWithHtml5(url);
          }
        },
        onstreamcompleted: function () {
          if (appRef && appRef.activeScreen === 'player') {
            try { avp.stop(); } catch (es) {}
            handlePlaybackError();
          }
        }
      });

      avp.prepareAsync(
        function () {
          if (currentUrl !== url || !avplayOpen) return;
          try {
            avp.play();
            setStatus(false, '');
            retryCount = 0;
            renderHud();
          } catch (ep) {
            stopAVPlay();
            playWithHtml5(url);
          }
        },
        function () {
          if (currentUrl !== url) return;
          stopAVPlay();
          playWithHtml5(url);
        }
      );
      return true;
    } catch (e) {
      stopAVPlay();
      return false;
    }
  }

  function playWithHtml5(url) {
    var v = getVideo();
    if (!v) return;
    document.getElementById('screen-player').style.background = '#000';
    v.style.display = '';
    var isM3u8 = /\.m3u8(\?|$)/i.test(url) || /mpegurl/i.test(url);
    var nativeHls = v.canPlayType('application/vnd.apple.mpegurl') !== '';

    function attachNative() {
      v.src = url;
      v.playbackRate = playbackSpeed;
      var p = v.play();
      if (p && typeof p.catch === 'function') {
        p.catch(function () {});
      }
    }

    if (isM3u8 && !nativeHls) {
      ensureHlsJs().then(function (Hls) {
        if (currentUrl !== url) return;
        if (Hls && Hls.isSupported()) {
          var bufMode = appRef ? appRef.settings.buffering_level : 'Standard';
          var maxBuf = bufMode === 'High' ? 60 : (bufMode === 'Low' ? 12 : 30);
          hlsInstance = new Hls({
            maxBufferLength: maxBuf,
            maxMaxBufferLength: maxBuf * 2,
            enableWorker: true,
            lowLatencyMode: bufMode === 'Low'
          });
          hlsInstance.loadSource(url);
          hlsInstance.attachMedia(v);
          hlsInstance.on(Hls.Events.MANIFEST_PARSED, function () {
            v.playbackRate = playbackSpeed;
            var mp = v.play();
            if (mp && typeof mp.catch === 'function') mp.catch(function () {});
            renderHud();
          });
          hlsInstance.on(Hls.Events.ERROR, function (_, data) {
            if (data && data.fatal) handlePlaybackError();
          });
        } else {
          attachNative();
        }
      });
    } else {
      attachNative();
    }
  }

  function playUrl(url, isRetry) {
    currentUrl = url;
    destroyHls();
    stopAVPlay();
    setStatus(true, isRetry ? global.tr('Переподключение…') : global.tr('Подключение к потоку…'));

    // On real Samsung Tizen TVs, prefer hardware-accelerated AVPlay (handles HLS, MPEG-TS, HEVC, AC3)
    if (hasAVPlay()) {
      if (playWithAVPlay(url)) return;
    }
    playWithHtml5(url);
  }

  function handlePlaybackError() {
    if (!appRef) return;
    if (retryCount < 2) {
      retryCount++;
      setTimeout(function () {
        if (appRef.activeScreen === 'player') playUrl(currentUrl, true);
      }, 1400);
      return;
    }
    if (appRef.settings.auto_fallback_streams && currentChannel) {
      var alt = appRef.getChannels().find(function (c) {
        return c.name === currentChannel.name && c.url !== currentChannel.url;
      });
      if (alt) {
        global.showToast(global.tr('Переподключение…') + ' ' + alt.name);
        openChannel(alt);
        return;
      }
    }
    setStatus(true, global.tr('Ошибка воспроизведения'));
  }

  function formatResolution(w, h) {
    if (!w || !h) return '';
    if ((appRef && appRef.settings.resolution_format) === 'Dimensions') {
      return w + 'x' + h;
    }
    if (w >= 3800 || h >= 2100) return '4K UHD';
    if (w >= 1900 || h >= 1060) return 'Full HD';
    if (w >= 1260 || h >= 700) return 'HD';
    return 'SD';
  }

  function renderHud() {
    if (!appRef || !currentChannel) return;
    var ic = global.OpenIPTVIcons.svg;
    var s = appRef.settings;
    var v = getVideo();
    var isArchive = !!archiveLiveUrl && currentUrl !== archiveLiveUrl;

    // Live / Archive badge + clock
    var liveBadge = document.getElementById('player-live-badge');
    if (liveBadge) {
      liveBadge.innerHTML = isArchive
        ? '<span class="archive-dot-badge">' + ic('history', 14) + ' ' + global.tr('Архив') + (archiveLabel ? ' · ' + escapeHtml(archiveLabel) : '') + '</span>'
        : '<span class="live-dot-badge">● ' + global.tr('Прямой эфир') + '</span>';
    }
    var clockEl = document.getElementById('player-clock');
    if (clockEl) {
      clockEl.style.display = s.show_clock ? 'inline' : 'none';
      clockEl.textContent = global.OpenIPTVModels.formatTimeHHMM(Date.now());
    }

    var backBtn = document.getElementById('player-back-btn');
    if (backBtn) backBtn.innerHTML = ic('arrowBack', 24);

    // Channel info & EPG
    var epg = appRef.getCurrentProgram(currentChannel);
    var nextEpg = appRef.getNextProgram(epg);
    var idx = appRef.getChannelDisplayIndex(currentChannel);
    var progRatio = 0;
    var epgTimeText = '';
    if (epg) {
      var now = Date.now();
      progRatio = Math.max(0, Math.min(1, (now - epg.startTime) / Math.max(1, epg.endTime - epg.startTime)));
      epgTimeText = global.OpenIPTVModels.formatTimeHHMM(epg.startTime) + '–' + global.OpenIPTVModels.formatTimeHHMM(epg.endTime);
    }

    // Stream technical badges
    var techBadges = [];
    if (s.show_resolution && v && v.videoWidth) techBadges.push(formatResolution(v.videoWidth, v.videoHeight));
    if (s.show_source) techBadges.push(currentUrl.split('/')[2] || 'Stream');
    if (s.show_fps && v && v.getVideoPlaybackQuality) {
      var q = v.getVideoPlaybackQuality();
      if (q && q.totalVideoFrames && v.currentTime > 1) {
        techBadges.push(Math.round(q.totalVideoFrames / v.currentTime) + ' fps');
      }
    }
    if (s.show_codecs && hlsInstance && hlsInstance.levels && hlsInstance.currentLevel >= 0) {
      var lv = hlsInstance.levels[hlsInstance.currentLevel];
      if (lv && lv.codecs) techBadges.push(lv.codecs.split(',')[0]);
      if (s.show_bitrate && lv && lv.bitrate) techBadges.push((lv.bitrate / 1000000).toFixed(1) + ' Mbps');
    } else if (s.show_bitrate && hlsInstance && hlsInstance.levels && hlsInstance.currentLevel >= 0) {
      var lv2 = hlsInstance.levels[hlsInstance.currentLevel];
      if (lv2 && lv2.bitrate) techBadges.push((lv2.bitrate / 1000000).toFixed(1) + ' Mbps');
    }

    var isFav = appRef.isFavorite(currentChannel.url);
    var isPaused = (usingAVPlay && hasAVPlay())
      ? (function () { try { return global.webapis.avplay.getState() === 'PAUSED'; } catch (e) { return false; } })()
      : (v && v.paused);
    var logoHtml = currentChannel.logoUrl
      ? '<img src="' + escapeAttr(currentChannel.logoUrl) + '" alt="" onerror="this.style.display=\'none\'">'
      : '<span>' + escapeHtml((currentChannel.name || '?').slice(0, 2).toUpperCase()) + '</span>';

    var bottom = document.getElementById('player-bottom-card');
    if (!bottom) return;
    bottom.innerHTML =
      '<div class="player-meta-row">' +
        '<div class="channel-logo-box" style="width:62px;height:62px;">' + logoHtml + '</div>' +
        '<div style="flex:1;min-width:0;">' +
          '<div style="display:flex;align-items:center;gap:10px;flex-wrap:wrap;">' +
            (idx > 0 ? '<span class="channel-num" style="font-size:0.95em;">' + idx + '</span>' : '') +
            '<h2 style="font-size:1.5em;font-weight:800;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">' + escapeHtml(currentChannel.name) + '</h2>' +
            '<div class="player-stream-badges">' + techBadges.map(function (b) { return '<span class="tech-badge">' + escapeHtml(b) + '</span>'; }).join('') + '</div>' +
          '</div>' +
          '<div style="margin-top:4px;color:var(--text-muted);font-size:0.98em;">' +
            (epg ? '<strong>' + epgTimeText + '</strong> ' + escapeHtml(epg.title) : global.tr('Нет информации о программе')) +
            (nextEpg ? ' <span style="opacity:0.7;">→ ' + escapeHtml(nextEpg.title) + '</span>' : '') +
          '</div>' +
        '</div>' +
      '</div>' +
      (epg ? global.OpenIPTVEffects.renderEpgProgress(progRatio, s.epg_progress_style) : '') +
      '<div class="player-controls-row">' +
        '<div class="player-transport">' +
          '<button class="player-round-btn focusable btn-focus-scale" data-paction="prev" title="' + global.tr('CH+ / CH-') + '">' + ic('prev', 22) + '</button>' +
          '<button class="player-play-btn focusable btn-focus-scale" data-paction="playpause">' + ic(isPaused ? 'play' : 'pause', 30) + '</button>' +
          '<button class="player-round-btn focusable btn-focus-scale" data-paction="next">' + ic('next', 22) + '</button>' +
          (isArchive ? '<button class="pill-btn primary focusable" data-paction="live">' + ic('live', 18) + ' ' + global.tr('В прямой эфир') + '</button>' : '') +
        '</div>' +
        '<div class="player-transport" style="flex-wrap:wrap;">' +
          '<button class="player-round-btn focusable btn-focus-scale" data-paction="channels" title="' + global.tr('Каналы') + '">' + ic('list', 20) + '</button>' +
          '<button class="player-round-btn focusable btn-focus-scale" data-paction="archive" title="' + global.tr('Архив') + '">' + ic('history', 20) + '</button>' +
          '<button class="player-round-btn focusable btn-focus-scale" data-paction="audio" title="' + global.tr('Звуковые дорожки') + '">' + ic('audio', 20) + '</button>' +
          '<button class="player-round-btn focusable btn-focus-scale" data-paction="subtitles" title="' + global.tr('Субтитры') + '">' + ic('subtitles', 20) + '</button>' +
          '<button class="player-round-btn focusable btn-focus-scale" data-paction="aspect" title="' + global.tr('Отображение пропорций видео') + '">' + ic('aspect', 20) + '</button>' +
          '<button class="player-round-btn focusable btn-focus-scale" data-paction="speed" title="' + global.tr('Скорость воспроизведения') + '">' + ic('speed', 20) + '</button>' +
          '<button class="player-round-btn focusable btn-focus-scale ' + (isFav ? 'active' : '') + '" data-paction="fav" title="' + global.tr('Избранное') + '">' + ic(isFav ? 'star' : 'starOutline', 20) + '</button>' +
          '<button class="player-round-btn focusable btn-focus-scale" data-paction="reload" title="' + global.tr('Обновить') + '">' + ic('refresh', 20) + '</button>' +
          '<button class="player-round-btn focusable btn-focus-scale" data-paction="sleep" title="' + global.tr('Таймер сна') + '">' + ic('sleep', 20) + '</button>' +
        '</div>' +
      '</div>';

    bottom.querySelectorAll('[data-paction]').forEach(function (btn) {
      btn.onclick = function (e) {
        e.stopPropagation();
        showHud();
        handleAction(btn.getAttribute('data-paction'));
      };
    });
  }

  function handleAction(action) {
    var v = getVideo();
    if (!currentChannel || !appRef) return;
    switch (action) {
      case 'playpause':
        if (usingAVPlay && hasAVPlay() && avplayOpen) {
          try {
            var st = global.webapis.avplay.getState();
            if (st === 'PAUSED') global.webapis.avplay.play();
            else if (st === 'PLAYING') global.webapis.avplay.pause();
          } catch (ea) {}
        } else if (v.paused) {
          var pp = v.play();
          if (pp && typeof pp.catch === 'function') pp.catch(function () {});
        } else v.pause();
        renderHud();
        break;
      case 'prev': zap(-1); break;
      case 'next': zap(1); break;
      case 'live':
        if (archiveLiveUrl) {
          var live = archiveLiveUrl;
          archiveLiveUrl = null;
          archiveLabel = '';
          playUrl(live, false);
          renderHud();
        }
        break;
      case 'channels': openQuickDrawer(); break;
      case 'archive': openArchiveModal(); break;
      case 'audio': openAudioTracksModal(); break;
      case 'subtitles': openSubtitlesModal(); break;
      case 'aspect':
        var modes = ['16:9', 'Fit', 'Fill', '4:3'];
        var nextIdx = (modes.indexOf(appRef.settings.aspect_ratio_mode) + 1) % modes.length;
        appRef.updateSetting('aspect_ratio_mode', modes[nextIdx]);
        applyAspectRatio();
        global.showToast(global.tr('Отображение пропорций видео') + ': ' + modes[nextIdx]);
        break;
      case 'speed': openSpeedBoostModal(); break;
      case 'fav':
        appRef.toggleFavorite(currentChannel.url);
        renderHud();
        break;
      case 'reload':
        retryCount = 0;
        playUrl(currentUrl, false);
        break;
      case 'sleep': openSleepModal(); break;
    }
  }

  function openArchiveModal() {
    var progs = appRef.getProgramsForChannel(currentChannel);
    var now = Date.now();
    var past = progs.filter(function (p) { return p.endTime <= now && p.startTime >= now - 14 * 24 * 3600 * 1000; })
      .sort(function (a, b) { return b.startTime - a.startTime; }).slice(0, 40);

    var liveBase = archiveLiveUrl || currentChannel.url;
    var mode = appRef.settings.catchup_mode || 'Auto';
    var html = '<div class="modal-title">' + global.tr('Архив') + ' — ' + escapeHtml(currentChannel.name) + '</div>' +
      '<div class="chips-wrap">' +
      [1, 2, 4, 12, 24].map(function (h) {
        return '<button class="opt-chip focusable" data-rel-h="' + h + '">' + global.tr('Перемотать на {0} часов', h) + '</button>';
      }).join('') +
      '</div>';

    if (past.length) {
      html += '<div class="menu-list" style="max-height:360px;overflow-y:auto;">' +
        past.map(function (p, i) {
          return '<button class="menu-item-btn focusable" data-arch-idx="' + i + '">' +
            '<span style="color:var(--primary);font-weight:800;min-width:96px;">' +
              global.OpenIPTVModels.formatDateDDMM(p.startTime) + ' ' + global.OpenIPTVModels.formatTimeHHMM(p.startTime) +
            '</span>' +
            '<span style="flex:1;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;">' + escapeHtml(p.title) + '</span>' +
          '</button>';
        }).join('') + '</div>';
    } else {
      html += '<p style="color:var(--text-muted);font-size:0.92em;">' + global.tr('Архивных передач в загруженном EPG не найдено. Можно попробовать относительную перемотку Flussonic.') + '</p>';
    }
    html += '<div class="modal-actions"><button class="pill-btn focusable" data-close-modal="1">' + global.tr('Закрыть') + '</button></div>';

    appRef.openModal(html, function (box) {
      box.querySelectorAll('[data-rel-h]').forEach(function (btn) {
        btn.onclick = function () {
          var hrs = parseInt(btn.getAttribute('data-rel-h'), 10);
          var url = global.CatchupUrlBuilder.buildRelative(liveBase, mode, hrs * 3600);
          if (url) {
            archiveLiveUrl = liveBase;
            archiveLabel = '-' + hrs + 'h';
            appRef.closeModal();
            playUrl(url, false);
            renderHud();
          }
        };
      });
      box.querySelectorAll('[data-arch-idx]').forEach(function (btn) {
        btn.onclick = function () {
          var p = past[parseInt(btn.getAttribute('data-arch-idx'), 10)];
          var url = global.CatchupUrlBuilder.build(liveBase, currentChannel.catchupSource, currentChannel.catchup || mode, p.startTime, p.endTime);
          if (url) {
            archiveLiveUrl = liveBase;
            archiveLabel = global.OpenIPTVModels.formatTimeHHMM(p.startTime);
            appRef.closeModal();
            playUrl(url, false);
            renderHud();
          }
        };
      });
    });
  }

  function openAudioTracksModal() {
    var tracks = [];
    if (hlsInstance && hlsInstance.audioTracks && hlsInstance.audioTracks.length) {
      tracks = hlsInstance.audioTracks.map(function (t, i) {
        return { label: t.name || t.lang || ('Track ' + (i + 1)), active: i === hlsInstance.audioTrack, idx: i };
      });
    }
    var html = '<div class="modal-title">' + global.tr('Звуковые дорожки') + '</div>';
    if (!tracks.length) {
      html += '<p style="color:var(--text-muted);">' + global.tr('Нет доступных аудиодорожек') + '</p>';
    } else {
      html += '<div class="menu-list">' + tracks.map(function (t) {
        return '<button class="menu-item-btn focusable" data-at="' + t.idx + '">' +
          (t.active ? global.OpenIPTVIcons.svg('check', 18) : '') + ' ' + escapeHtml(t.label) + '</button>';
      }).join('') + '</div>';
    }
    html += '<div class="modal-actions"><button class="pill-btn focusable" data-close-modal="1">' + global.tr('Закрыть') + '</button></div>';
    appRef.openModal(html, function (box) {
      box.querySelectorAll('[data-at]').forEach(function (btn) {
        btn.onclick = function () {
          if (hlsInstance) hlsInstance.audioTrack = parseInt(btn.getAttribute('data-at'), 10);
          appRef.closeModal();
        };
      });
    });
  }

  function openSubtitlesModal() {
    var subs = [];
    if (hlsInstance && hlsInstance.subtitleTracks && hlsInstance.subtitleTracks.length) {
      subs = hlsInstance.subtitleTracks.map(function (t, i) {
        return { label: t.name || t.lang || ('Sub ' + (i + 1)), active: i === hlsInstance.subtitleTrack, idx: i };
      });
    }
    var html = '<div class="modal-title">' + global.tr('Субтитры') + '</div>';
    if (!subs.length) {
      html += '<p style="color:var(--text-muted);">' + global.tr('Нет доступных субтитров') + '</p>';
    } else {
      html += '<div class="menu-list">' +
        '<button class="menu-item-btn focusable" data-st="-1">' + global.tr('Выключено') + '</button>' +
        subs.map(function (t) {
          return '<button class="menu-item-btn focusable" data-st="' + t.idx + '">' +
            (t.active ? global.OpenIPTVIcons.svg('check', 18) : '') + ' ' + escapeHtml(t.label) + '</button>';
        }).join('') + '</div>';
    }
    html += '<div class="modal-actions"><button class="pill-btn focusable" data-close-modal="1">' + global.tr('Закрыть') + '</button></div>';
    appRef.openModal(html, function (box) {
      box.querySelectorAll('[data-st]').forEach(function (btn) {
        btn.onclick = function () {
          if (hlsInstance) hlsInstance.subtitleTrack = parseInt(btn.getAttribute('data-st'), 10);
          appRef.closeModal();
        };
      });
    });
  }

  function openSpeedBoostModal() {
    var speeds = [0.5, 0.75, 1.0, 1.25, 1.5, 2.0];
    var boosts = [1.0, 1.25, 1.5, 2.0];
    var html = '<div class="modal-title">' + global.tr('Скорость воспроизведения') + ' & ' + global.tr('Усиление звука') + '</div>' +
      '<div class="form-field"><label>' + global.tr('Скорость воспроизведения') + '</label><div class="chips-wrap">' +
      speeds.map(function (sp) {
        return '<button class="opt-chip focusable ' + (sp === playbackSpeed ? 'selected' : '') + '" data-spd="' + sp + '">' + sp + 'x</button>';
      }).join('') + '</div></div>' +
      '<div class="form-field"><label>' + global.tr('Усиление звука') + '</label><div class="chips-wrap">' +
      boosts.map(function (b) {
        return '<button class="opt-chip focusable ' + (b === volumeBoost ? 'selected' : '') + '" data-bst="' + b + '">' + Math.round(b * 100) + '%</button>';
      }).join('') + '</div></div>' +
      '<div class="modal-actions"><button class="pill-btn focusable" data-close-modal="1">' + global.tr('Закрыть') + '</button></div>';
    appRef.openModal(html, function (box) {
      box.querySelectorAll('[data-spd]').forEach(function (btn) {
        btn.onclick = function () {
          playbackSpeed = parseFloat(btn.getAttribute('data-spd'));
          getVideo().playbackRate = playbackSpeed;
          appRef.closeModal();
        };
      });
      box.querySelectorAll('[data-bst]').forEach(function (btn) {
        btn.onclick = function () {
          volumeBoost = parseFloat(btn.getAttribute('data-bst'));
          applyVolumeBoost();
          appRef.closeModal();
        };
      });
    });
  }

  function openSleepModal() {
    var opts = [0, 15, 30, 45, 60, 90, 120];
    var html = '<div class="modal-title">' + global.tr('Таймер сна') + '</div><div class="chips-wrap">' +
      opts.map(function (m) {
        return '<button class="opt-chip focusable ' + (appRef.settings.sleep_timer_minutes === m ? 'selected' : '') + '" data-slp="' + m + '">' +
          (m === 0 ? global.tr('Выключено') : m + ' ' + global.tr('мин')) + '</button>';
      }).join('') + '</div>' +
      '<div class="modal-actions"><button class="pill-btn focusable" data-close-modal="1">' + global.tr('Закрыть') + '</button></div>';
    appRef.openModal(html, function (box) {
      box.querySelectorAll('[data-slp]').forEach(function (btn) {
        btn.onclick = function () {
          var mins = parseInt(btn.getAttribute('data-slp'), 10);
          appRef.updateSetting('sleep_timer_minutes', mins);
          scheduleSleepTimer(mins);
          global.showToast(global.tr('Таймер сна') + ': ' + (mins === 0 ? global.tr('Выключено') : mins + ' ' + global.tr('мин')));
          appRef.closeModal();
        };
      });
    });
  }

  function scheduleSleepTimer(mins) {
    if (sleepTimerId) { clearTimeout(sleepTimerId); sleepTimerId = null; }
    if (mins > 0) {
      sleepTimerId = setTimeout(function () {
        if (appRef && appRef.activeScreen === 'player') {
          close();
          global.showToast(global.tr('Таймер сна'));
        }
      }, mins * 60 * 1000);
    }
  }

  function openQuickDrawer() {
    var drawer = document.getElementById('quick-channel-drawer');
    var listEl = document.getElementById('quick-list');
    var titleEl = document.getElementById('quick-drawer-title');
    var closeBtn = document.getElementById('quick-drawer-close');
    if (!drawer || !listEl || !appRef) return;
    titleEl.textContent = global.tr('Каналы');
    closeBtn.innerHTML = global.OpenIPTVIcons.svg('close', 20);
    closeBtn.onclick = closeQuickDrawer;
    var list = appRef.getFilteredChannels().slice(0, 200);
    listEl.innerHTML = list.map(function (ch, i) {
      var active = currentChannel && ch.url === currentChannel.url;
      return '<button class="menu-item-btn focusable" data-qidx="' + i + '" style="' + (active ? 'border-color:var(--primary);color:var(--primary);' : '') + '">' +
        '<span class="channel-num">' + (i + 1) + '</span>' +
        '<span style="flex:1;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;">' + escapeHtml(ch.name) + '</span>' +
      '</button>';
    }).join('');
    listEl.querySelectorAll('[data-qidx]').forEach(function (btn) {
      btn.onclick = function () {
        var ch = list[parseInt(btn.getAttribute('data-qidx'), 10)];
        closeQuickDrawer();
        openChannel(ch);
      };
    });
    drawer.classList.add('open');
    var first = listEl.querySelector('.focusable');
    if (first) first.focus();
  }

  function closeQuickDrawer() {
    var drawer = document.getElementById('quick-channel-drawer');
    if (drawer) drawer.classList.remove('open');
  }

  function showHud() {
    var hud = document.getElementById('player-hud');
    if (!hud) return;
    hud.classList.add('visible');
    renderHud();
    if (hudTimer) clearTimeout(hudTimer);
    var sec = Math.max(2, (appRef && appRef.settings.auto_hide_timeout) || 4);
    hudTimer = setTimeout(function () {
      var drawer = document.getElementById('quick-channel-drawer');
      if (drawer && drawer.classList.contains('open')) return;
      hideHud();
    }, sec * 1000);
  }

  function hideHud() {
    var hud = document.getElementById('player-hud');
    if (hud) hud.classList.remove('visible');
    if (hudTimer) { clearTimeout(hudTimer); hudTimer = null; }
  }

  function isHudVisible() {
    var hud = document.getElementById('player-hud');
    return !!(hud && hud.classList.contains('visible'));
  }

  function zap(delta) {
    if (!appRef || !currentChannel) return;
    var list = appRef.getFilteredChannels();
    if (!list.length) list = appRef.getChannels();
    if (!list.length) return;
    var idx = -1;
    for (var i = 0; i < list.length; i++) {
      if (list[i].url === currentChannel.url) { idx = i; break; }
    }
    var nextIdx = (idx + delta + list.length) % list.length;
    openChannel(list[nextIdx]);
  }

  function handleNumericDigit(d) {
    numericBuffer = (numericBuffer + d).slice(0, 4);
    var osd = document.getElementById('numeric-osd');
    if (osd) {
      osd.textContent = numericBuffer;
      osd.classList.add('visible');
    }
    if (numericTimer) clearTimeout(numericTimer);
    numericTimer = setTimeout(function () {
      var num = parseInt(numericBuffer, 10);
      numericBuffer = '';
      if (osd) osd.classList.remove('visible');
      var list = appRef.getFilteredChannels();
      if (!isNaN(num) && num >= 1 && num <= list.length) {
        openChannel(list[num - 1]);
      }
    }, 1100);
  }

  function openChannel(channel) {
    if (!channel || !appRef) return;
    currentChannel = channel;
    archiveLiveUrl = null;
    archiveLabel = '';
    retryCount = 0;
    appRef.recordChannelOpened(channel);
    appRef.setScreen('player');
    applyAspectRatio();
    playUrl(channel.url, false);
    showHud();
    if (viewTimeInterval) clearInterval(viewTimeInterval);
    viewTimeInterval = setInterval(function () {
      if (appRef.activeScreen === 'player' && currentChannel) {
        appRef.addViewingTime(currentChannel.url, 15000);
      }
    }, 15000);
  }

  function close() {
    closeQuickDrawer();
    hideHud();
    destroyHls();
    stopAVPlay();
    suspendedUrl = null;
    var v = getVideo();
    if (v) {
      v.pause();
      v.removeAttribute('src');
      v.load();
    }
    if (viewTimeInterval) { clearInterval(viewTimeInterval); viewTimeInterval = null; }
    setStatus(false, '');
    if (appRef) appRef.setScreen('main');
  }

  function suspend() {
    if (!appRef || appRef.activeScreen !== 'player') return;
    suspendedUrl = currentUrl;
    if (usingAVPlay && hasAVPlay()) {
      try { global.webapis.avplay.suspend(); } catch (e) { stopAVPlay(); }
    } else {
      var v = getVideo();
      if (v) { try { v.pause(); } catch (e2) {} }
    }
  }

  function restore() {
    if (!appRef || appRef.activeScreen !== 'player') return;
    if (usingAVPlay && hasAVPlay()) {
      try { global.webapis.avplay.restore(); } catch (e) {
        if (suspendedUrl) playUrl(suspendedUrl, true);
      }
    } else if (suspendedUrl) {
      var v = getVideo();
      if (v && v.paused) {
        var p = v.play();
        if (p && typeof p.catch === 'function') p.catch(function () {});
      }
    }
  }

  function handleBack() {
    var drawer = document.getElementById('quick-channel-drawer');
    if (drawer && drawer.classList.contains('open')) {
      closeQuickDrawer();
      return;
    }
    if (isHudVisible()) {
      hideHud();
    } else {
      close();
    }
  }

  function init(app) {
    appRef = app;
    var v = getVideo();
    if (v) {
      v.addEventListener('playing', function () {
        setStatus(false, '');
        retryCount = 0;
        renderHud();
      });
      v.addEventListener('waiting', function () {
        setStatus(true, global.tr('Подключение к потоку…'));
      });
      v.addEventListener('error', function () {
        if (appRef && appRef.activeScreen === 'player') handlePlaybackError();
      });
      v.addEventListener('click', function () {
        if (isHudVisible()) hideHud(); else showHud();
      });
    }
    var backBtn = document.getElementById('player-back-btn');
    if (backBtn) backBtn.onclick = function (e) { e.stopPropagation(); close(); };
    scheduleSleepTimer(app.settings.sleep_timer_minutes || 0);
  }

  function escapeHtml(s) {
    return String(s || '').replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
  }
  function escapeAttr(s) {
    return escapeHtml(s).replace(/'/g, '&#39;');
  }

  global.OpenIPTVPlayer = {
    init: init,
    openChannel: openChannel,
    close: close,
    suspend: suspend,
    restore: restore,
    handleBack: handleBack,
    showHud: showHud,
    hideHud: hideHud,
    isHudVisible: isHudVisible,
    zap: zap,
    handleNumericDigit: handleNumericDigit,
    handleAction: handleAction,
    isDrawerOpen: function () {
      var d = document.getElementById('quick-channel-drawer');
      return !!(d && d.classList.contains('open'));
    }
  };
})(window);
