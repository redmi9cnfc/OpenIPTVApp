/* OpenIPTV TizenOS - Complete Settings Screen (all 8 sections from SettingsScreen.kt) */
(function (global) {
  'use strict';

  var activePage = null;
  var searchQuery = '';

  var PAGES = [
    { id: 'PLAYLISTS', icon: 'list', title: 'Плейлисты и EPG', subtitle: 'Управление плейлистами M3U, источниками EPG и синхронизация' },
    { id: 'APPEARANCE', icon: 'palette', title: 'Внешний вид и тема', subtitle: 'Цветовые темы, Material You 3, стили интерфейса, формы значков, шрифты и размер списка' },
    { id: 'PLAYER', icon: 'play', title: 'Плеер и воспроизведение', subtitle: 'Соотношение сторон, декодирование, буферизация, фоновый режим и таймер сна' },
    { id: 'REMOTE', icon: 'remote', title: 'Пульт и быстрые клавиши', subtitle: 'Управление с пульта LG Magic Remote, цветные кнопки и переключение каналов' },
    { id: 'CATEGORIES', icon: 'category', title: 'Категории и каналы', subtitle: 'Режим отображения, сортировка групп, скрытие категорий и каналов' },
    { id: 'NAVIGATION', icon: 'nav', title: 'Навигация и управление', subtitle: 'Поведение кнопки Назад, жесты управления и отображение ссылок' },
    { id: 'BACKUP', icon: 'backup', title: 'Резервное копирование и сеть', subtitle: 'Экспорт и импорт настроек, родительский контроль и очистка кэша' },
    { id: 'ABOUT', icon: 'info', title: 'О приложении и сообщество', subtitle: 'Обновления приложения, Telegram, GitHub и сброс данных' }
  ];

  var SEARCH_INDEX = [
    { title: 'Плейлисты', page: 'PLAYLISTS', kw: 'm3u xtream playlist url' },
    { title: 'Источники EPG (Телепрограмма)', page: 'PLAYLISTS', kw: 'epg xmltv guide' },
    { title: 'Язык приложения', page: 'APPEARANCE', kw: 'language lang русский english' },
    { title: 'Стиль UI', page: 'APPEARANCE', kw: 'material3 liquid glass style' },
    { title: 'Профиль Liquid Glass', page: 'APPEARANCE', kw: 'soft round drop lip glass' },
    { title: 'Тема', page: 'APPEARANCE', kw: 'dark light amOLED halloween winter theme' },
    { title: 'Цвет акцента', page: 'APPEARANCE', kw: 'accent color blue green red purple' },
    { title: 'Цвет панелей и карточек', page: 'APPEARANCE', kw: 'panel color graphite midnight emerald' },
    { title: 'Форма значков Material You 3', page: 'APPEARANCE', kw: 'badge shape cookie clover star' },
    { title: 'Кастомный интерфейс (JSON)', page: 'APPEARANCE', kw: 'custom json cyberpunk gold monet' },
    { title: 'Размер элементов списка', page: 'APPEARANCE', kw: 'list size cards grid layout' },
    { title: 'Стиль прогресса EPG', page: 'APPEARANCE', kw: 'wavy glowing solid progress' },
    { title: 'Отображение пропорций видео', page: 'PLAYER', kw: 'aspect ratio 16:9 4:3 fit fill' },
    { title: 'Буферизация потока', page: 'PLAYER', kw: 'buffer buffering' },
    { title: 'Таймер сна', page: 'PLAYER', kw: 'sleep timer' },
    { title: 'Режим архива (Catch-up)', page: 'PLAYER', kw: 'archive catchup flussonic xtream' },
    { title: 'Пульт и быстрые клавиши', page: 'REMOTE', kw: 'remote magic ch+ red green yellow blue' },
    { title: 'Режим отображения категорий', page: 'CATEGORIES', kw: 'folders chips tabs dropdown sidebar' },
    { title: 'Скрытые категории', page: 'CATEGORIES', kw: 'hidden category hide' },
    { title: 'Поведение кнопки «Назад»', page: 'NAVIGATION', kw: 'back exit double press' },
    { title: 'Экспорт настроек (JSON)', page: 'BACKUP', kw: 'backup export import json' },
    { title: 'PIN-код родительского контроля', page: 'BACKUP', kw: 'pin parental lock password' },
    { title: 'Проверить обновления', page: 'ABOUT', kw: 'update github telegram version' }
  ];

  function esc(s) {
    return String(s || '').replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
  }

  function badgeHtml(app, iconName, colorOverride) {
    var col = colorOverride || global.OpenIPTVModels.BADGE_COLORS[app.settings.badge_color] || 'var(--badge-color)';
    return '<div class="badge-wrap">' +
      global.OpenIPTVIcons.badgeShapeSvg(app.settings.badge_shape, col, 48) +
      global.OpenIPTVIcons.svg(iconName, 22) +
    '</div>';
  }

  function toggleHtml(app, key, icon, title, subtitle) {
    var on = !!app.settings[key];
    return '<button class="settings-item focusable" data-toggle="' + key + '">' +
      badgeHtml(app, icon) +
      '<div class="item-text"><div class="item-title">' + global.tr(title) + '</div>' +
      (subtitle ? '<div class="item-subtitle">' + global.tr(subtitle) + '</div>' : '') + '</div>' +
      '<div class="toggle-switch ' + (on ? 'on' : '') + '"></div>' +
    '</button>';
  }

  function chipsSettingHtml(app, key, icon, title, subtitle, options) {
    var cur = app.settings[key];
    return '<div class="settings-item" style="flex-direction:column;align-items:stretch;">' +
      '<div style="display:flex;align-items:center;gap:16px;">' +
        badgeHtml(app, icon) +
        '<div class="item-text"><div class="item-title">' + global.tr(title) + '</div>' +
        (subtitle ? '<div class="item-subtitle">' + global.tr(subtitle) + '</div>' : '') + '</div>' +
      '</div>' +
      '<div class="chips-wrap">' +
        options.map(function (opt) {
          var sel = String(cur) === String(opt.value);
          return '<button class="opt-chip focusable ' + (sel ? 'selected' : '') + '" data-set-key="' + key + '" data-set-val="' + esc(opt.value) + '">' +
            esc(opt.label) + '</button>';
        }).join('') +
      '</div>' +
    '</div>';
  }

  function render(app) {
    var header = document.getElementById('settings-header');
    var body = document.getElementById('settings-body');
    if (!header || !body) return;
    var tr = global.tr;
    var ic = global.OpenIPTVIcons.svg;

    var curPageObj = activePage ? PAGES.find(function (p) { return p.id === activePage; }) : null;
    header.innerHTML =
      '<button class="icon-btn focusable btn-focus-scale" id="settings-back-btn">' + ic('arrowBack', 26) + '</button>' +
      '<h1>' + tr(curPageObj ? curPageObj.title : 'Настройки') + '</h1>';

    document.getElementById('settings-back-btn').onclick = function () {
      if (activePage) {
        activePage = null;
        render(app);
      } else {
        app.setScreen('main');
      }
    };

    if (!activePage) {
      var activePls = app.playlists.filter(function (p) { return p.enabled; }).length;
      var activeEpg = app.epgSources.filter(function (e) { return e.enabled; }).length;
      var ready = activePls > 0;
      var q = searchQuery.trim().toLowerCase();

      var html =
        '<div class="settings-search glass-surface">' +
          ic('search', 20) +
          '<input id="settings-search-input" type="text" placeholder="' + esc(tr('Поиск настроек: тема, EPG, плеер...')) + '" value="' + esc(searchQuery) + '">' +
          (searchQuery ? '<button class="icon-btn focusable" id="settings-search-clear">' + ic('close', 18) + '</button>' : '') +
        '</div>';

      if (q) {
        var hits = SEARCH_INDEX.filter(function (item) {
          return item.title.toLowerCase().indexOf(q) !== -1 ||
            tr(item.title).toLowerCase().indexOf(q) !== -1 ||
            item.kw.indexOf(q) !== -1;
        });
        if (!hits.length) {
          html += '<div class="empty-state"><div>' + tr('Ничего не найдено') + '</div></div>';
        } else {
          html += '<div class="menu-list">' + hits.map(function (h) {
            return '<button class="settings-item focusable" data-goto-page="' + h.page + '">' +
              badgeHtml(app, 'settings') +
              '<div class="item-text"><div class="item-title">' + tr(h.title) + '</div></div>' +
              ic('chevronRight', 22) +
            '</button>';
          }).join('') + '</div>';
        }
      } else {
        html +=
          '<div class="settings-hero glass-surface">' +
            '<div>' +
              '<h2 style="font-size:1.35em;font-weight:800;">' + tr(ready ? 'Всё готово' : 'Почти готово') + '</h2>' +
              '<p style="color:var(--text-muted);margin-top:4px;">' + tr(ready ? 'Отличная работа! Все службы настроены и готовы к работе.' : 'Настройте плейлисты или EPG для полноценной работы.') + '</p>' +
            '</div>' +
            '<div class="settings-stats">' +
              '<div class="stat-chip"><strong>' + activePls + '</strong><span>' + tr('Активные плейлисты') + '</span></div>' +
              '<div class="stat-chip"><strong>' + activeEpg + '</strong><span>' + tr('Источники EPG') + '</span></div>' +
              '<div class="stat-chip"><strong>v' + global.OpenIPTVModels.APP_VERSION + '</strong><span>' + tr('Версия приложения') + '</span></div>' +
              '<div class="stat-chip"><strong>' + esc(app.settings.theme_mode) + '</strong><span>' + tr('Тема оформл.') + '</span></div>' +
            '</div>' +
          '</div>' +
          '<div class="settings-section-title">' + tr('Категории настроек') + '</div>' +
          '<div class="settings-cat-grid">' +
            PAGES.map(function (p) {
              return '<button class="settings-cat-card glass-surface focusable card-focus-scale" data-goto-page="' + p.id + '">' +
                badgeHtml(app, p.icon) +
                '<div class="item-text"><div class="item-title">' + tr(p.title) + '</div>' +
                '<div class="item-subtitle">' + tr(p.subtitle) + '</div></div>' +
                ic('chevronRight', 22) +
              '</button>';
            }).join('') +
          '</div>';
      }
      body.innerHTML = html;
      bindCommon(app, body);
      var sInp = document.getElementById('settings-search-input');
      if (sInp) {
        sInp.oninput = function () { searchQuery = sInp.value; render(app); };
      }
      var sClr = document.getElementById('settings-search-clear');
      if (sClr) {
        sClr.onclick = function () { searchQuery = ''; render(app); };
      }
      body.querySelectorAll('[data-goto-page]').forEach(function (btn) {
        btn.onclick = function () {
          activePage = btn.getAttribute('data-goto-page');
          render(app);
        };
      });
      return;
    }

    // Sub-pages
    var content = '';
    if (activePage === 'PLAYLISTS') content = renderPlaylistsPage(app);
    else if (activePage === 'APPEARANCE') content = renderAppearancePage(app);
    else if (activePage === 'PLAYER') content = renderPlayerPage(app);
    else if (activePage === 'REMOTE') content = renderRemotePage(app);
    else if (activePage === 'CATEGORIES') content = renderCategoriesPage(app);
    else if (activePage === 'NAVIGATION') content = renderNavigationPage(app);
    else if (activePage === 'BACKUP') content = renderBackupPage(app);
    else if (activePage === 'ABOUT') content = renderAboutPage(app);

    body.innerHTML = content;
    bindCommon(app, body);
    bindPageActions(app, body);
  }

  function renderPlaylistsPage(app) {
    var tr = global.tr;
    var ic = global.OpenIPTVIcons.svg;
    var html = '<div class="settings-section-title">' + tr('Плейлисты') + '</div>' +
      '<div class="chips-wrap" style="margin-bottom:12px;">' +
        '<button class="pill-btn primary focusable" data-action="add-playlist">' + ic('plus', 18) + ' ' + tr('Добавить плейлист') + '</button>' +
        '<button class="pill-btn focusable" data-action="choose-country">' + ic('globe', 18) + ' ' + tr('Выберите страну') + '</button>' +
        '<button class="pill-btn focusable" data-action="add-xtream">' + ic('plus', 18) + ' ' + tr('Добавить Xtream Codes') + '</button>' +
        '<button class="pill-btn focusable" data-action="import-playlist-file">' + ic('file', 18) + ' ' + tr('Импорт из файла') + '</button>' +
        '<button class="pill-btn focusable" data-action="refresh-playlists">' + ic('refresh', 18) + ' ' + tr('Обновить плейлист') + '</button>' +
      '</div>';

    app.playlists.forEach(function (pl, i) {
      html += '<div class="settings-item glass-surface">' +
        badgeHtml(app, 'list', pl.isSelected ? 'var(--primary)' : undefined) +
        '<div class="item-text">' +
          '<div class="item-title">' + esc(pl.name) + (pl.isSelected ? ' ✓' : '') + (!pl.enabled ? ' (' + tr('Отключен') + ')' : '') + '</div>' +
          '<div class="item-subtitle">' + (pl.channelCount || 0) + ' ' + tr('каналов') + ' · ' + esc(pl.autoUpdateInterval || 'On launch') +
            (app.settings.hide_playlist_url ? '' : ' · ' + esc(pl.url)) + '</div>' +
        '</div>' +
        '<div style="display:flex;gap:6px;">' +
          '<button class="pill-btn focusable" data-pl-select="' + i + '">' + tr('Открыть') + '</button>' +
          '<button class="icon-btn focusable" data-pl-del="' + i + '" title="' + tr('Удалить') + '">' + ic('trash', 18) + '</button>' +
        '</div>' +
      '</div>';
    });

    html += '<div class="settings-section-title">' + tr('Источники EPG (Телепрограмма)') + '</div>' +
      '<div class="chips-wrap" style="margin-bottom:12px;">' +
        '<button class="pill-btn primary focusable" data-action="add-epg">' + ic('plus', 18) + ' ' + tr('Добавить EPG') + '</button>' +
        '<button class="pill-btn focusable" data-action="refresh-epg">' + ic('refresh', 18) + ' ' + tr('Обновить EPG') + '</button>' +
        '<button class="pill-btn danger focusable" data-action="clear-epg">' + ic('trash', 18) + ' ' + tr('Очистить EPG кэш') + ' (' + app.epgPrograms.length + ')</button>' +
      '</div>';

    app.epgSources.forEach(function (src, i) {
      html += '<div class="settings-item glass-surface">' +
        badgeHtml(app, 'epgSearch') +
        '<div class="item-text">' +
          '<div class="item-title">' + esc(src.name) + '</div>' +
          '<div class="item-subtitle">' + esc(src.url) + '</div>' +
        '</div>' +
        '<button class="icon-btn focusable" data-epg-del="' + i + '">' + ic('trash', 18) + '</button>' +
      '</div>';
    });

    html += '<div class="settings-section-title">' + tr('CORS-прокси (опционально для браузера)') + '</div>' +
      '<div class="settings-item glass-surface" style="flex-direction:column;align-items:stretch;">' +
        '<div class="item-subtitle">' + tr('На реальном ТВ Samsung TizenOS обычно не нужен. Используйте только при тесте в Chrome/Firefox.') + '</div>' +
        '<div style="display:flex;gap:8px;margin-top:8px;">' +
          '<input class="form-input focusable" id="cors-proxy-input" placeholder="https://corsproxy.io/?" value="' + esc(app.settings.cors_proxy || '') + '">' +
          '<button class="pill-btn primary focusable" data-action="save-cors">' + tr('Сохранить') + '</button>' +
        '</div>' +
      '</div>';
    return html;
  }

  function renderAppearancePage(app) {
    var tr = global.tr;
    var M = global.OpenIPTVModels;
    var html = '<div class="settings-section-title">' + tr('Язык и дизайн') + '</div>';

    html += chipsSettingHtml(app, 'language', 'globe', 'Язык приложения', 'Выберите язык отображения интерфейса', [
      { value: 'system', label: tr('Как в системе') },
      { value: 'ru', label: tr('Русский') },
      { value: 'en', label: tr('Английский') }
    ]);

    html += chipsSettingHtml(app, 'ui_style', 'palette', 'Стиль UI', 'Оформление поверхностей и карточек', [
      { value: 'Material3', label: 'Material You 3' },
      { value: 'LiquidGlass', label: 'Liquid Glass' }
    ]);

    if (app.settings.ui_style === 'LiquidGlass') {
      html += chipsSettingHtml(app, 'liquid_glass_type', 'apps', 'Профиль Liquid Glass', 'Тип оптической кромки стекла', [
        { value: 'Soft', label: 'Soft' },
        { value: 'Round', label: 'Round' },
        { value: 'Drop', label: 'Drop' },
        { value: 'Lip', label: 'Lip' }
      ]);
    }

    html += chipsSettingHtml(app, 'theme_mode', 'palette', 'Тема', 'Цветовая палитра приложения', [
      { value: 'Dark', label: tr('Тёмная') },
      { value: 'Light', label: tr('Светлая') },
      { value: 'AMOLED', label: tr('Чёрная') },
      { value: 'Halloween', label: tr('Хеллоуин') },
      { value: 'Winter', label: tr('Зима') }
    ]);

    html += '<div class="settings-item glass-surface" style="flex-direction:column;align-items:stretch;">' +
      '<div style="display:flex;align-items:center;gap:16px;">' + badgeHtml(app, 'palette') +
      '<div class="item-text"><div class="item-title">' + tr('Цвет акцента') + '</div></div></div>' +
      '<div class="chips-wrap">' + Object.keys(M.ACCENT_COLORS).map(function (name) {
        return '<button class="color-dot focusable ' + (app.settings.accent_color === name ? 'selected' : '') + '" style="background:' + M.ACCENT_COLORS[name] + '" data-set-key="accent_color" data-set-val="' + name + '" title="' + name + '"></button>';
      }).join('') + '</div></div>';

    html += '<div class="settings-item glass-surface" style="flex-direction:column;align-items:stretch;">' +
      '<div style="display:flex;align-items:center;gap:16px;">' + badgeHtml(app, 'star') +
      '<div class="item-text"><div class="item-title">' + tr('Цвет бейджиков') + '</div></div></div>' +
      '<div class="chips-wrap">' + Object.keys(M.BADGE_COLORS).map(function (name) {
        return '<button class="color-dot focusable ' + (app.settings.badge_color === name ? 'selected' : '') + '" style="background:' + M.BADGE_COLORS[name] + '" data-set-key="badge_color" data-set-val="' + name + '" title="' + name + '"></button>';
      }).join('') + '</div></div>';

    html += chipsSettingHtml(app, 'panel_color', 'category', 'Цвет панелей и карточек', null, [
      { value: 'Auto', label: tr('Авто') },
      { value: 'Dark Blue', label: tr('Тёмно-синий') },
      { value: 'Graphite', label: tr('Графит') },
      { value: 'Deep Purple', label: tr('Тёмно-фиолетовый') },
      { value: 'Midnight', label: tr('Полуночный') },
      { value: 'Emerald', label: tr('Изумрудный') }
    ]);

    html += chipsSettingHtml(app, 'badge_shape', 'star', 'Форма значков Material You 3', null,
      M.BADGE_SHAPES.map(function (s) { return { value: s, label: s }; })
    );

    html += '<div class="settings-section-title">' + tr('Анимация и эффекты Material You 3') + '</div>';
    html += toggleHtml(app, 'icon_rotation_enabled', 'refresh', 'Анимация поворота значков', null);
    html += toggleHtml(app, 'expressive_glow', 'star', 'Подсветка фокуса карточек', null);
    html += toggleHtml(app, 'ambient_canvas', 'palette', 'Анимированный фоновый свет', null);
    html += toggleHtml(app, 'motion_blur', 'speed', 'Размытие при прокрутке', null);

    html += chipsSettingHtml(app, 'card_corner_radius', 'category', 'Закругление карточек', null,
      [10, 14, 18, 22, 26, 30].map(function (r) { return { value: r, label: r + ' px' }; })
    );
    html += chipsSettingHtml(app, 'spring_scale', 'speed', 'Сила отклика фокуса (Scale)', null,
      [1.0, 1.04, 1.06, 1.08, 1.10, 1.14].map(function (sc) { return { value: sc, label: sc.toFixed(2) + 'x' }; })
    );
    html += chipsSettingHtml(app, 'epg_progress_style', 'live', 'Стиль прогресса EPG', null, [
      { value: 'Wavy', label: tr('Волнистый') },
      { value: 'Glowing', label: tr('Светящийся') },
      { value: 'Solid', label: tr('Сплошной') }
    ]);
    html += chipsSettingHtml(app, 'player_glass_tint', 'tv', 'Стиль стекла плеера', null, [
      { value: 'Dark Glass', label: tr('Тёмное стекло') },
      { value: 'AMOLED Pitch Black', label: tr('AMOLED Черный') },
      { value: 'Transparent', label: tr('Прозрачный') },
      { value: 'Accent Tint', label: tr('Оттенок акцента') }
    ]);

    html += '<div class="settings-section-title">' + tr('Списки и шрифты') + '</div>';
    html += chipsSettingHtml(app, 'list_size', 'list', 'Размер элементов списка', null,
      M.LIST_SIZES.map(function (ls) { return { value: ls, label: ls }; })
    );
    html += chipsSettingHtml(app, 'font_size', 'apps', 'Размер текста', null,
      [14, 16, 18, 20, 22, 24].map(function (fs) { return { value: fs, label: fs + ' px' }; })
    );
    html += toggleHtml(app, 'show_clock', 'history', 'Показывать часы', null);
    html += chipsSettingHtml(app, 'top_bar_position', 'sidebar', 'Позиция верхней панели', null, [
      { value: 'Top', label: 'Top' },
      { value: 'Bottom', label: 'Bottom' },
      { value: 'Left', label: 'Left' }
    ]);
    html += toggleHtml(app, 'dynamic_category_icons', 'folder', 'Динамические иконки категорий', null);
    html += toggleHtml(app, 'show_folder_header_and_back', 'arrowBack', 'Заголовок папки и кнопка Назад', null);

    html += '<div class="settings-section-title">' + tr('Кастомный интерфейс (JSON)') + '</div>' +
      '<div class="chips-wrap">' +
        '<button class="pill-btn primary focusable" data-action="edit-custom-theme">' + tr('Редактировать кастомную тему') + '</button>' +
        '<button class="pill-btn focusable" data-preset="Cyberpunk">' + tr('Вставить Cyberpunk') + '</button>' +
        '<button class="pill-btn focusable" data-preset="Gold">' + tr('Вставить Gold') + '</button>' +
        '<button class="pill-btn focusable" data-preset="Monet">' + tr('Вставить Monet') + '</button>' +
        '<button class="pill-btn focusable" data-action="random-theme">' + tr('Случайная тема') + '</button>' +
        '<button class="pill-btn danger focusable" data-action="reset-theme">' + tr('Сбросить тему') + '</button>' +
      '</div>';
    return html;
  }

  function renderPlayerPage(app) {
    var tr = global.tr;
    return toggleHtml(app, 'auto_start_last', 'play', 'Автозапуск последнего канала', null) +
      toggleHtml(app, 'auto_fallback_streams', 'refresh', 'Автопереключение потока при ошибке', null) +
      toggleHtml(app, 'full_screen_by_default', 'aspect', 'Открывать видео в полный экран', null) +
      toggleHtml(app, 'reload_stream_on_toggle', 'refresh', 'Перезагружать видео поток', null) +
      chipsSettingHtml(app, 'aspect_ratio_mode', 'aspect', 'Отображение пропорций видео', null, [
        { value: '16:9', label: '16:9' },
        { value: 'Fit', label: 'Fit' },
        { value: 'Fill', label: 'Fill' },
        { value: '4:3', label: '4:3' }
      ]) +
      chipsSettingHtml(app, 'buffering_level', 'speed', 'Буферизация потока', null, [
        { value: 'Low', label: tr('Низкая') },
        { value: 'Standard', label: tr('Стандартная') },
        { value: 'High', label: tr('Высокая') }
      ]) +
      chipsSettingHtml(app, 'auto_hide_timeout', 'history', 'Автоскрытие панели управления', null,
        [2, 3, 4, 5, 7, 10].map(function (s) { return { value: s, label: s + ' ' + tr('сек') }; })
      ) +
      chipsSettingHtml(app, 'sleep_timer_minutes', 'sleep', 'Таймер сна', null,
        [0, 15, 30, 45, 60, 90, 120].map(function (m) { return { value: m, label: m === 0 ? tr('Выключено') : m + ' ' + tr('мин') }; })
      ) +
      chipsSettingHtml(app, 'catchup_mode', 'history', 'Режим архива (Catch-up)', null, [
        { value: 'Auto', label: 'Auto' },
        { value: 'flussonic', label: 'Flussonic' },
        { value: 'xtream', label: 'Xtream' },
        { value: 'shift', label: 'Shift / Append' }
      ]) +
      '<div class="settings-section-title">Badges</div>' +
      toggleHtml(app, 'show_source', 'globe', 'Показывать источник потока', null) +
      toggleHtml(app, 'show_resolution', 'tv', 'Показывать разрешение', null) +
      toggleHtml(app, 'show_fps', 'speed', 'Показывать FPS', null) +
      toggleHtml(app, 'show_codecs', 'code', 'Показывать кодеки', null) +
      toggleHtml(app, 'show_bitrate', 'live', 'Показывать битрейт', null) +
      chipsSettingHtml(app, 'resolution_format', 'tv', 'Формат разрешения', null, [
        { value: 'Dimensions', label: tr('Размеры (1920x1080)') },
        { value: 'Labels', label: tr('Метки (Full HD)') }
      ]);
  }

  function renderRemotePage(app) {
    var tr = global.tr;
    var rows = [
      ['Стрелки ↑ ↓ ← →', 'Навигация по сетке и спискам / переключение каналов в плеере'],
      ['OK / Enter', 'Открыть канал, папку или показать панель управления'],
      ['Удержание OK / Жёлтая', 'Контекстное меню канала или папки'],
      ['CH+ / CH-', 'Следующий / предыдущий канал'],
      ['Цифры 0–9', 'Быстрый ввод номера канала'],
      ['Красная кнопка', 'Поиск каналов'],
      ['Зелёная кнопка', 'Обновить плейлист и EPG'],
      ['Синяя кнопка', 'Настройки / избранное в плеере'],
      ['Return (10009 / Esc)', 'Закрыть диалог, скрыть HUD или вернуться назад']
    ];
    return rows.map(function (r) {
      return '<div class="settings-item glass-surface">' +
        badgeHtml(app, 'remote') +
        '<div class="item-text"><div class="item-title">' + tr(r[0]) + '</div>' +
        '<div class="item-subtitle">' + tr(r[1]) + '</div></div></div>';
    }).join('') +
      '<div class="settings-section-title">' + tr('Примечание о Android Auto / LSPosed') + '</div>' +
      '<div class="settings-item glass-surface"><div class="item-subtitle">' + tr('Модули Android Auto и LSPosed специфичны для Android и не применяются на Samsung TizenOS.') + '</div></div>';
  }

  function renderCategoriesPage(app) {
    var tr = global.tr;
    var html = chipsSettingHtml(app, 'category_display_mode', 'folder', 'Режим отображения категорий', null, [
      { value: 'Folders', label: tr('Папки категорий') },
      { value: 'Chips', label: tr('Горизонтальная лента') },
      { value: 'Tabs', label: tr('Вкладки') },
      { value: 'Dropdown', label: tr('Выпадающий список') },
      { value: 'Sidebar', label: tr('Боковая панель') }
    ]) +
    chipsSettingHtml(app, 'group_sort_order', 'list', 'Сортировка групп', null, [
      { value: 'Provider', label: tr('Как у провайдера') },
      { value: 'Alphabetical', label: tr('По алфавиту') }
    ]) +
    toggleHtml(app, 'show_channel_numbers', 'apps', 'Номера каналов', null) +
    toggleHtml(app, 'enable_channel_preview', 'tv', 'Превью канала при фокусе', null) +
    toggleHtml(app, 'enable_preview_audio', 'audio', 'Звук в превью', null);

    if (app.hiddenCategories.length) {
      html += '<div class="settings-section-title">' + tr('Скрытые категории') + '</div>' +
        '<div class="chips-wrap">' + app.hiddenCategories.map(function (c) {
          return '<button class="opt-chip focusable" data-unhide-cat="' + esc(c) + '">' + esc(c) + ' ✕</button>';
        }).join('') + '</div>';
    }
    if (app.hiddenChannels.length) {
      html += '<div class="settings-section-title">' + tr('Скрытые каналы') + '</div>' +
        '<button class="pill-btn focusable" data-action="unhide-all-channels">' + tr('Показать канал') + ' (' + app.hiddenChannels.length + ')</button>';
    }
    return html;
  }

  function renderNavigationPage(app) {
    var tr = global.tr;
    return chipsSettingHtml(app, 'back_behavior', 'arrowBack', 'Поведение кнопки «Назад»', null, [
      { value: 'Double press to exit', label: tr('Двойное нажатие для выхода') },
      { value: 'Exit', label: tr('Выход') },
      { value: 'Confirm', label: tr('Подтверждение') }
    ]) +
    toggleHtml(app, 'hide_playlist_url', 'lock', 'Скрывать ссылку у плейлиста на главном экране', null) +
    '<div class="settings-section-title">' + tr('Стартовый адрес MSX') + '</div>' +
    '<div class="settings-item glass-surface" style="gap:10px;">' +
      '<input class="form-input focusable" id="msx-url-input" value="' + esc(app.settings.msx_start_url || 'http://msx.benzac.de') + '">' +
      '<button class="pill-btn primary focusable" data-action="save-msx">' + tr('Сохранить') + '</button>' +
    '</div>';
  }

  function renderBackupPage(app) {
    var tr = global.tr;
    var ic = global.OpenIPTVIcons.svg;
    return '<div class="settings-section-title">' + tr('Экспорт настроек (JSON)') + '</div>' +
      '<div class="chips-wrap">' +
        '<button class="pill-btn primary focusable" data-action="export-download">' + ic('backup', 18) + ' ' + tr('Скачать файл') + '</button>' +
        '<button class="pill-btn focusable" data-action="export-copy">' + tr('Копировать JSON') + '</button>' +
        '<button class="pill-btn focusable" data-action="import-file">' + tr('Импорт настроек (JSON)') + '</button>' +
        '<button class="pill-btn focusable" data-action="import-paste">' + tr('Вставьте JSON резервной копии') + '</button>' +
      '</div>' +
      '<div class="settings-section-title">' + tr('Родительский контроль') + '</div>' +
      '<div class="settings-item glass-surface">' +
        badgeHtml(app, 'lock') +
        '<div class="item-text"><div class="item-title">' + tr('PIN-код родительского контроля') + '</div>' +
        '<div class="item-subtitle">' + (app.settings.parental_pin ? '●●●●' : tr('Выключено')) + '</div></div>' +
        '<div style="display:flex;gap:8px;">' +
          '<button class="pill-btn primary focusable" data-action="set-pin">' + tr('Установить PIN') + '</button>' +
          (app.settings.parental_pin ? '<button class="pill-btn danger focusable" data-action="clear-pin">' + tr('Сбросить PIN') + '</button>' : '') +
        '</div>' +
      '</div>' +
      '<div class="settings-section-title">' + tr('Очистить кэш') + '</div>' +
      '<button class="settings-item focusable" data-action="clear-cache">' +
        badgeHtml(app, 'trash') +
        '<div class="item-text"><div class="item-title">' + tr('Очистить кэш') + '</div></div>' +
      '</button>';
  }

  function renderAboutPage(app) {
    var tr = global.tr;
    return '<div class="settings-section-title">' + tr('Сообщество и обновления') + '</div>' +
      '<button class="settings-item focusable" data-open-ext="' + global.OpenIPTVModels.TELEGRAM_URL + '">' +
        badgeHtml(app, 'telegram', '#26A5E4') +
        '<div class="item-text"><div class="item-title">Telegram</div>' +
        '<div class="item-subtitle">' + tr('Официальный канал и чат поддержки') + '</div></div>' +
      '</button>' +
      '<button class="settings-item focusable" data-open-ext="' + global.OpenIPTVModels.GITHUB_URL + '">' +
        badgeHtml(app, 'code', '#333') +
        '<div class="item-text"><div class="item-title">GitHub</div>' +
        '<div class="item-subtitle">' + tr('Исходный код проекта OpenIPTV') + '</div></div>' +
      '</button>' +
      '<button class="settings-item focusable" data-action="check-update">' +
        badgeHtml(app, 'update') +
        '<div class="item-text"><div class="item-title">' + tr('Проверить обновления') + '</div>' +
        '<div class="item-subtitle">OpenIPTV v' + global.OpenIPTVModels.APP_VERSION + ' (TizenOS' + (function () { var di = global.TizenPlatform && global.TizenPlatform.getDeviceInfo ? global.TizenPlatform.getDeviceInfo() : null; return di && di.model ? (' · ' + di.model + (di.tizenVersion ? ' · Tizen ' + di.tizenVersion : '')) : ''; })() + ')</div></div>' +
      '</button>' +
      '<button class="settings-item focusable" data-action="clear-all">' +
        badgeHtml(app, 'trash', '#E53935') +
        '<div class="item-text"><div class="item-title">' + tr('Очистить данные приложения') + '</div>' +
        '<div class="item-subtitle">' + tr('Сброс всех сохраненных плейлистов и EPG') + '</div></div>' +
      '</button>';
  }

  function bindCommon(app, body) {
    body.querySelectorAll('[data-toggle]').forEach(function (btn) {
      btn.onclick = function () {
        var key = btn.getAttribute('data-toggle');
        app.updateSetting(key, !app.settings[key]);
        render(app);
      };
    });
    body.querySelectorAll('[data-set-key]').forEach(function (btn) {
      btn.onclick = function () {
        var key = btn.getAttribute('data-set-key');
        var raw = btn.getAttribute('data-set-val');
        var val = raw;
        if (['font_size', 'card_corner_radius', 'auto_hide_timeout', 'sleep_timer_minutes'].indexOf(key) !== -1) val = parseInt(raw, 10);
        else if (key === 'spring_scale') val = parseFloat(raw);
        app.updateSetting(key, val);
        if (key === 'language') global.I18n.apply(val);
        render(app);
      };
    });
  }

  function bindPageActions(app, body) {
    var tr = global.tr;
    body.querySelectorAll('[data-pl-select]').forEach(function (b) {
      b.onclick = function () {
        var pl = app.playlists[parseInt(b.getAttribute('data-pl-select'), 10)];
        if (pl) { app.selectPlaylist(pl.id); render(app); }
      };
    });
    body.querySelectorAll('[data-pl-del]').forEach(function (b) {
      b.onclick = function () {
        app.deletePlaylist(parseInt(b.getAttribute('data-pl-del'), 10));
        render(app);
      };
    });
    body.querySelectorAll('[data-epg-del]').forEach(function (b) {
      b.onclick = function () {
        app.deleteEpgSource(parseInt(b.getAttribute('data-epg-del'), 10));
        render(app);
      };
    });
    body.querySelectorAll('[data-unhide-cat]').forEach(function (b) {
      b.onclick = function () {
        app.unhideCategory(b.getAttribute('data-unhide-cat'));
        render(app);
      };
    });
    body.querySelectorAll('[data-preset]').forEach(function (b) {
      b.onclick = function () {
        var name = b.getAttribute('data-preset');
        var preset = global.OpenIPTVModels.CUSTOM_THEME_PRESETS[name];
        if (preset) {
          app.updateSetting('custom_theme_json', JSON.stringify(preset, null, 2));
          if (preset.uiStyle) app.updateSetting('ui_style', preset.uiStyle);
          global.showToast(tr('Кастомная тема интерфейса применена!'));
          render(app);
        }
      };
    });
    body.querySelectorAll('[data-open-ext]').forEach(function (b) {
      b.onclick = function () { app.openExternalUrl(b.getAttribute('data-open-ext')); };
    });

    body.querySelectorAll('[data-action]').forEach(function (b) {
      b.onclick = function () {
        var a = b.getAttribute('data-action');
        if (a === 'add-playlist') app.openAddPlaylistModal();
        else if (a === 'choose-country') app.openOnboardingModal();
        else if (a === 'add-xtream') app.openAddXtreamModal();
        else if (a === 'import-playlist-file') document.getElementById('playlist-file-input').click();
        else if (a === 'refresh-playlists') app.refreshSelectedPlaylist();
        else if (a === 'add-epg') app.openAddEpgModal();
        else if (a === 'refresh-epg') app.refreshAllEpg();
        else if (a === 'clear-epg') app.clearEpgCache().then(function () { render(app); });
        else if (a === 'save-cors') {
          app.updateSetting('cors_proxy', (document.getElementById('cors-proxy-input').value || '').trim());
          global.showToast(tr('Сохранить'));
        } else if (a === 'save-msx') {
          app.updateSetting('msx_start_url', (document.getElementById('msx-url-input').value || '').trim());
          global.showToast(tr('Сохранить'));
        } else if (a === 'edit-custom-theme') openCustomThemeModal(app);
        else if (a === 'random-theme') {
          var rt = global.OpenIPTVModels.generateRandomCustomTheme();
          app.updateSetting('custom_theme_json', JSON.stringify(rt, null, 2));
          app.updateSetting('ui_style', rt.uiStyle);
          global.showToast(tr('Кастомная тема интерфейса применена!'));
          render(app);
        } else if (a === 'reset-theme') {
          app.updateSetting('custom_theme_json', '');
          global.showToast(tr('Тема сброшена'));
          render(app);
        } else if (a === 'unhide-all-channels') {
          app.unhideAllChannels();
          render(app);
        } else if (a === 'export-download') app.exportBackupDownload();
        else if (a === 'export-copy') app.exportBackupCopy();
        else if (a === 'import-file') document.getElementById('backup-file-input').click();
        else if (a === 'import-paste') app.openImportBackupPasteModal();
        else if (a === 'set-pin') app.openSetPinModal(function () { render(app); });
        else if (a === 'clear-pin') {
          app.updateSetting('parental_pin', '');
          global.showToast(tr('PIN-код сброшен'));
          render(app);
        } else if (a === 'clear-cache') {
          global.OpenIPTVStore.clearCacheOnly().then(function () { global.showToast(tr('Кэш очищен')); });
        } else if (a === 'check-update') checkUpdates();
        else if (a === 'clear-all') {
          if (global.confirm(tr('Вы уверены, что хотите удалить все данные?'))) {
            global.OpenIPTVStore.clearAllData().then(function () { location.reload(); });
          }
        }
      };
    });
  }

  function openCustomThemeModal(app) {
    var tr = global.tr;
    var cur = app.settings.custom_theme_json || JSON.stringify(global.OpenIPTVModels.CUSTOM_THEME_PRESETS.Cyberpunk, null, 2);
    var html = '<div class="modal-title">' + tr('Редактировать кастомную тему') + '</div>' +
      '<textarea class="form-textarea focusable" id="custom-theme-ta">' + esc(cur) + '</textarea>' +
      '<div class="modal-actions">' +
        '<button class="pill-btn focusable" data-close-modal="1">' + tr('Отмена') + '</button>' +
        '<button class="pill-btn primary focusable" id="apply-custom-theme-btn">' + tr('Применить тему') + '</button>' +
      '</div>';
    app.openModal(html, function (box) {
      box.querySelector('#apply-custom-theme-btn').onclick = function () {
        var val = box.querySelector('#custom-theme-ta').value;
        try {
          var parsed = JSON.parse(val);
          if (!parsed || typeof parsed !== 'object') throw new Error('Invalid');
          app.updateSetting('custom_theme_json', JSON.stringify(parsed, null, 2));
          if (parsed.uiStyle) app.updateSetting('ui_style', parsed.uiStyle);
          app.closeModal();
          global.showToast(tr('Кастомная тема интерфейса применена!'));
          render(app);
        } catch (e) {
          global.showToast(tr('Ошибка: неверный формат JSON темы!'));
        }
      };
    });
  }

  function checkUpdates() {
    global.showToast(global.tr('Проверка обновлений…'));
    fetch(global.OpenIPTVModels.GITHUB_RELEASES_API)
      .then(function (r) { return r.json(); })
      .then(function (data) {
        var tag = data && data.tag_name ? data.tag_name : '';
        if (tag && tag.replace(/^v/i, '') !== global.OpenIPTVModels.APP_VERSION) {
          global.showToast(global.tr('Доступно обновление: {0}', tag));
        } else {
          global.showToast(global.tr('Установлена последняя версия'));
        }
      })
      .catch(function () {
        global.showToast('Update check failed');
      });
  }

  global.OpenIPTVSettings = {
    render: render,
    handleBack: function (app) {
      if (activePage) {
        activePage = null;
        render(app);
        return true;
      }
      app.setScreen('main');
      return true;
    },
    openPlaylists: function (app) {
      activePage = 'PLAYLISTS';
      app.setScreen('settings');
    }
  };
})(window);
