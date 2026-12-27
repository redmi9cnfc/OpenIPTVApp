/* OpenIPTV TizenOS - Seasonal Effects & Theme Engine (port of SeasonalEffects.kt + MainActivity.kt) */
(function (global) {
  'use strict';

  var seasonalRaf = null;
  var currentSeasonalTheme = null;

  function stopSeasonal() {
    if (seasonalRaf) {
      cancelAnimationFrame(seasonalRaf);
      seasonalRaf = null;
    }
    var canvas = document.getElementById('seasonal-canvas');
    if (canvas) {
      var ctx = canvas.getContext('2d');
      ctx.clearRect(0, 0, canvas.width, canvas.height);
    }
  }

  function startSeasonal(themeMode) {
    currentSeasonalTheme = themeMode;
    stopSeasonal();
    if (themeMode !== 'Winter' && themeMode !== 'Halloween') return;

    var canvas = document.getElementById('seasonal-canvas');
    if (!canvas) return;
    var ctx = canvas.getContext('2d');
    var start = performance.now();

    function resize() {
      canvas.width = global.innerWidth;
      canvas.height = global.innerHeight;
    }
    resize();

    function draw(now) {
      if (currentSeasonalTheme !== themeMode) return;
      var w = canvas.width;
      var h = canvas.height;
      ctx.clearRect(0, 0, w, h);
      var period = themeMode === 'Winter' ? 9000 : 6500;
      var progress = ((now - start) % period) / period;

      if (themeMode === 'Winter') {
        ctx.fillStyle = 'rgba(221, 245, 255, 0.85)';
        ctx.strokeStyle = 'rgba(221, 245, 255, 0.6)';
        ctx.lineWidth = 0.9;
        for (var i = 0; i < 150; i++) {
          var xBase = (i * 73.7) % w;
          var yBase = (i * 97.3) % h;
          var y = ((yBase + progress * (h + 30)) % (h + 30)) - 15;
          var drift = Math.sin(progress * Math.PI * 2 + i) * 13;
          var x = Math.max(0, Math.min(w, xBase + drift));
          var r = i % 5 === 0 ? 2.7 : 1.5;
          ctx.beginPath();
          ctx.arc(x, y, r, 0, Math.PI * 2);
          ctx.fill();
          if (i % 3 === 0) {
            ctx.beginPath();
            ctx.moveTo(x - 3, y); ctx.lineTo(x + 3, y);
            ctx.moveTo(x, y - 3); ctx.lineTo(x, y + 3);
            ctx.stroke();
          }
        }
      } else {
        // Halloween cobwebs + spiders
        ctx.strokeStyle = 'rgba(213, 181, 232, 0.4)';
        ctx.lineWidth = 1;
        for (var corner = 0; corner <= 1; corner++) {
          var cx = corner === 0 ? 0 : w;
          var inward = corner === 0 ? 1 : -1;
          for (var ray = 0; ray <= 12; ray++) {
            var angle = (ray * 12 - 42) * Math.PI / 180;
            ctx.beginPath();
            ctx.moveTo(cx, 0);
            ctx.lineTo(cx + inward * Math.cos(angle) * 200, Math.sin(angle) * 200);
            ctx.stroke();
          }
          for (var ring = 1; ring <= 6; ring++) {
            var rr = ring * 38;
            ctx.beginPath();
            for (var step = 0; step <= 24; step++) {
              var a = (step / 24) * (Math.PI / 2.4) - 0.25;
              var px = cx + inward * Math.cos(a) * rr;
              var py = Math.sin(a) * rr;
              if (step === 0) ctx.moveTo(px, py); else ctx.lineTo(px, py);
            }
            ctx.stroke();
          }
        }
        for (var s = 0; s <= 7; s++) {
          var sx = Math.max(12, Math.min(w - 12, w * (0.18 + s * 0.115) + Math.sin(progress * Math.PI * 2 + s) * 28));
          var sy = ((progress * (h + 24) + s * h / 3) % (h + 24)) - 12;
          ctx.strokeStyle = 'rgba(32, 19, 41, 0.85)';
          ctx.lineWidth = 1.2;
          ctx.beginPath();
          ctx.moveTo(sx, sy - 22);
          ctx.lineTo(sx, sy);
          ctx.stroke();
          ctx.fillStyle = '#201329';
          ctx.beginPath();
          ctx.arc(sx, sy, 4, 0, Math.PI * 2);
          ctx.fill();
          ctx.fillStyle = '#ff8a26';
          ctx.beginPath();
          ctx.arc(sx - 1.2, sy - 0.6, 1, 0, Math.PI * 2);
          ctx.fill();
          for (var leg = 0; leg <= 2; leg++) {
            var dy = (leg - 1) * 3.5;
            ctx.beginPath();
            ctx.moveTo(sx - 2, sy + dy); ctx.lineTo(sx - 7, sy + dy - 2);
            ctx.moveTo(sx + 2, sy + dy); ctx.lineTo(sx + 7, sy + dy - 2);
            ctx.stroke();
          }
        }
      }
      seasonalRaf = requestAnimationFrame(draw);
    }
    seasonalRaf = requestAnimationFrame(draw);
  }

  function applyTheme(settings) {
    var root = document.documentElement;
    var body = document.body;
    var M = global.OpenIPTVModels;

    var custom = null;
    if (settings.custom_theme_json) {
      try {
        var parsed = JSON.parse(settings.custom_theme_json);
        if (parsed && parsed.enabled) custom = parsed;
      } catch (e) { custom = null; }
    }

    var accentHex = M.ACCENT_COLORS[settings.accent_color] || '#2196F3';
    var badgeHex = M.BADGE_COLORS[settings.badge_color] || accentHex;
    var panelPair = M.PANEL_COLORS[settings.panel_color] || M.PANEL_COLORS.Auto;
    var isLight = false;

    var bg, surface, surfaceHigh, surfaceVar, primary, secondary, text, textMuted;
    if (custom) {
      isLight = !!custom.isLightTheme;
      bg = custom.backgroundColorHex || (isLight ? '#FFFFFF' : '#121212');
      surface = custom.surfaceColorHex || (isLight ? '#F5F5F5' : '#1E1E1E');
      surfaceHigh = custom.topBarColorHex || panelPair[0];
      surfaceVar = custom.surfaceVariantColorHex || panelPair[1];
      primary = custom.primaryColorHex || accentHex;
      secondary = custom.secondaryColorHex || custom.accentColorHex || primary;
      text = custom.textColorHex || (isLight ? '#12151C' : '#F6F7F8');
      textMuted = custom.secondaryTextColorHex || (isLight ? '#4A5162' : '#B0B8CC');
      badgeHex = custom.badgeColorHex || badgeHex;
    } else if (settings.theme_mode === 'Light') {
      isLight = true;
      bg = '#F6F7FB'; surface = '#FFFFFF'; surfaceHigh = '#ECEFF5'; surfaceVar = '#E3E7F0';
      primary = accentHex; secondary = accentHex; text = '#14171F'; textMuted = '#5A6272';
    } else if (settings.theme_mode === 'AMOLED') {
      bg = '#000000'; surface = '#08080A'; surfaceHigh = '#121214'; surfaceVar = '#16161A';
      primary = accentHex; secondary = accentHex; text = '#F4F6FB'; textMuted = '#9EA6B6';
    } else if (settings.theme_mode === 'Halloween') {
      bg = '#160D20'; surface = '#24152E'; surfaceHigh = '#2F1C3C'; surfaceVar = '#3B234A';
      primary = '#FF7518'; secondary = '#9B4DCA'; text = '#FFF6EC'; textMuted = '#CEBBD9';
    } else if (settings.theme_mode === 'Winter') {
      bg = '#071827'; surface = '#102B40'; surfaceHigh = '#153752'; surfaceVar = '#1D476B';
      primary = '#8ED8FF'; secondary = '#B8E7FF'; text = '#EEF8FF'; textMuted = '#A8CBE0';
    } else {
      bg = '#121212'; surface = '#1E1E1E'; surfaceHigh = panelPair[0]; surfaceVar = panelPair[1];
      primary = accentHex; secondary = '#64B5F6'; text = '#F3F5F8'; textMuted = '#AAB2BF';
    }

    root.style.setProperty('--bg', bg);
    root.style.setProperty('--surface', surface);
    root.style.setProperty('--surface-high', surfaceHigh);
    root.style.setProperty('--surface-variant', surfaceVar);
    root.style.setProperty('--primary', primary);
    root.style.setProperty('--secondary', secondary);
    root.style.setProperty('--badge-color', badgeHex);
    root.style.setProperty('--text', text);
    root.style.setProperty('--text-muted', textMuted);
    root.style.setProperty('--border', isLight ? 'rgba(0,0,0,0.12)' : 'rgba(255,255,255,0.12)');
    root.style.setProperty('--card-radius', (settings.card_corner_radius || 22) + 'px');
    root.style.setProperty('--spring-scale', String(settings.spring_scale || 1.08));
    root.style.setProperty('--base-font', Math.max(14, settings.font_size || 18) + 'px');

    var hudBg = 'rgba(14, 19, 27, 0.76)';
    if (settings.player_glass_tint === 'AMOLED Pitch Black') hudBg = 'rgba(0, 0, 0, 0.90)';
    else if (settings.player_glass_tint === 'Transparent') hudBg = 'rgba(0, 0, 0, 0.34)';
    else if (settings.player_glass_tint === 'Accent Tint') hudBg = 'rgba(20, 34, 58, 0.82)';
    root.style.setProperty('--player-hud-bg', hudBg);

    /* Dynamic concrete CSS fallback for legacy TizenOS TVs (Tizen 2.3–3.0) where CSS var() is unsupported */
    var dynEl = document.getElementById('dynamic-theme-css');
    if (dynEl) {
      var borderCol = isLight ? 'rgba(0,0,0,0.14)' : 'rgba(255,255,255,0.14)';
      var rad = (settings.card_corner_radius || 22) + 'px';
      var fsz = Math.max(14, settings.font_size || 18) + 'px';
      var sc = String(settings.spring_scale || 1.08);
      dynEl.textContent =
        'html,body{background:' + bg + ';color:' + text + ';font-size:' + fsz + ';}' +
        '.control-bar,.modal-box,.settings-hero,.portal-header{background:' + surfaceHigh + ';border-color:' + borderCol + ';}' +
        '.channel-card,.continue-card,.settings-cat-card,.settings-item,.menu-item-btn,.country-card,.sidebar-cat-item,.preview-pane{background:' + surface + ';border-color:' + borderCol + ';border-radius:' + rad + ';}' +
        '.folder-card,.search-bar,.cat-chip,.opt-chip,.pill-btn,.cat-dropdown-select,.portal-input,.form-input,.form-textarea,.form-select,.settings-search{background:' + surfaceVar + ';border-color:' + borderCol + ';}' +
        '.brand-title,.folder-visual,.count-pill,.stat-chip strong,.settings-section-title,.channel-num{color:' + primary + ';}' +
        '.cat-chip.active,.opt-chip.selected,.pill-btn.primary,.toggle-switch.on,.player-play-btn,.player-round-btn.active,.icon-btn.active,.epg-solid-fill{background:' + primary + ';border-color:' + primary + ';color:#fff;}' +
        '.cat-tab.active{color:' + primary + ';border-bottom-color:' + primary + ';}' +
        '.sidebar-cat-item.active{border-color:' + primary + ';color:' + primary + ';}' +
        '.focusable:focus,.focusable.tv-focus{border-color:' + primary + ' !important;}' +
        '.card-focus-scale:focus,.card-focus-scale.tv-focus{-webkit-transform:scale(' + sc + ');transform:scale(' + sc + ');}' +
        '.playlist-badge-name,.live-clock,.folder-count,.channel-epg,.channel-epg-next,.item-subtitle,.cat-tab,.stat-chip span,.form-field label,.portal-notice,.empty-state{color:' + textMuted + ';}' +
        '.player-hud-card{background:' + hudBg + ';}';
    }

    body.classList.toggle('theme-light', isLight);
    body.classList.toggle('ui-glass', settings.ui_style === 'LiquidGlass');
    body.classList.remove('glass-soft', 'glass-round', 'glass-drop', 'glass-lip');
    body.classList.add('glass-' + String(settings.liquid_glass_type || 'Soft').toLowerCase());
    body.classList.toggle('glow-enabled', settings.expressive_glow !== false);
    body.classList.toggle('icon-rotation', !!settings.icon_rotation_enabled);

    var app = document.getElementById('app');
    if (app) {
      app.classList.remove('bar-top', 'bar-bottom', 'bar-left');
      app.classList.add('bar-' + String(settings.top_bar_position || 'Top').toLowerCase());
    }

    var amb = document.getElementById('ambient-canvas');
    if (amb) amb.style.display = settings.ambient_canvas !== false ? 'block' : 'none';

    startSeasonal(custom ? '' : settings.theme_mode);
  }

  function renderEpgProgress(progress, style) {
    var pct = Math.max(0, Math.min(100, Math.round((progress || 0) * 100)));
    if (style === 'Glowing') {
      return '<div class="epg-progress-wrap"><div class="epg-solid-track"><div class="epg-glow-fill" style="width:' + pct + '%"></div></div></div>';
    }
    if (style === 'Solid') {
      return '<div class="epg-progress-wrap"><div class="epg-solid-track"><div class="epg-solid-fill" style="width:' + pct + '%"></div></div></div>';
    }
    // Wavy SVG sine wave (WavyEpgProgressBar in ExpressiveEpgProgress.kt)
    var w = 220;
    var filled = Math.max(0, Math.min(w, w * (progress || 0)));
    var pts = [];
    for (var x = 0; x <= filled; x += 4) {
      var y = 5 + Math.sin((x / 20) * Math.PI * 2) * 2.6;
      pts.push((x === 0 ? 'M' : 'L') + x.toFixed(1) + ' ' + y.toFixed(1));
    }
    var trackLine = filled < w
      ? '<line x1="' + filled.toFixed(1) + '" y1="5" x2="' + w + '" y2="5" stroke="rgba(160,170,190,0.35)" stroke-width="2.5" stroke-linecap="round"/>'
      : '';
    var wavePath = filled > 1
      ? '<path d="' + pts.join('') + '" fill="none" stroke="var(--primary)" stroke-width="3" stroke-linecap="round"/>'
      : '';
    return '<div class="epg-progress-wrap"><svg viewBox="0 0 ' + w + ' 10" preserveAspectRatio="none" style="width:100%;height:10px">' + trackLine + wavePath + '</svg></div>';
  }

  global.OpenIPTVEffects = {
    applyTheme: applyTheme,
    stopSeasonal: stopSeasonal,
    renderEpgProgress: renderEpgProgress
  };

  global.addEventListener('resize', function () {
    if (currentSeasonalTheme === 'Winter' || currentSeasonalTheme === 'Halloween') {
      startSeasonal(currentSeasonalTheme);
    }
  });
})(window);
