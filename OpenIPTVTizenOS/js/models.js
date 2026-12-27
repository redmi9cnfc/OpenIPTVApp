/* OpenIPTV TizenOS - Models, Defaults, Themes, Policies (exact port of Android app) */
(function (global) {
  'use strict';

  var APP_VERSION = '6.4';
  var TELEGRAM_URL = 'https://t.me/+IB-WMBTo7ZxkNmZi';
  var GITHUB_URL = 'https://github.com/redmi9cnfc/OpenIPTVApp';
  var GITHUB_RELEASES_API = 'https://api.github.com/repos/redmi9cnfc/OpenIPTVApp/releases/latest';

  var DEFAULT_PLAYLISTS = [];

  var DEFAULT_EPG_SOURCES = [];

  var AVAILABLE_COUNTRIES = [
    { code: 'ru', flag: '🇷🇺', nameRu: 'Россия', nameEn: 'Russia', playlistUrl: 'https://ngrch.github.io/iptv/ru.m3u' },
    { code: 'ua', flag: '🇺🇦', nameRu: 'Украина', nameEn: 'Ukraine', playlistUrl: 'https://iptv-org.github.io/iptv/countries/ua.m3u' },
    { code: 'by', flag: '🇧🇾', nameRu: 'Беларусь', nameEn: 'Belarus', playlistUrl: 'https://iptv-org.github.io/iptv/countries/by.m3u' },
    { code: 'kz', flag: '🇰🇿', nameRu: 'Казахстан', nameEn: 'Kazakhstan', playlistUrl: 'https://iptv-org.github.io/iptv/countries/kz.m3u' },
    { code: 'us', flag: '🇺🇸', nameRu: 'США', nameEn: 'USA', playlistUrl: 'https://iptv-org.github.io/iptv/countries/us.m3u' },
    { code: 'gb', flag: '🇬🇧', nameRu: 'Великобритания', nameEn: 'United Kingdom', playlistUrl: 'https://iptv-org.github.io/iptv/countries/gb.m3u' },
    { code: 'de', flag: '🇩🇪', nameRu: 'Германия', nameEn: 'Germany', playlistUrl: 'https://iptv-org.github.io/iptv/countries/de.m3u' },
    { code: 'fr', flag: '🇫🇷', nameRu: 'Франция', nameEn: 'France', playlistUrl: 'https://iptv-org.github.io/iptv/countries/fr.m3u' },
    { code: 'tr', flag: '🇹🇷', nameRu: 'Турция', nameEn: 'Turkey', playlistUrl: 'https://iptv-org.github.io/iptv/countries/tr.m3u' },
    { code: 'es', flag: '🇪🇸', nameRu: 'Испания', nameEn: 'Spain', playlistUrl: 'https://iptv-org.github.io/iptv/countries/es.m3u' },
    { code: 'it', flag: '🇮🇹', nameRu: 'Италия', nameEn: 'Italy', playlistUrl: 'https://iptv-org.github.io/iptv/countries/it.m3u' },
    { code: 'pl', flag: '🇵🇱', nameRu: 'Польша', nameEn: 'Poland', playlistUrl: 'https://iptv-org.github.io/iptv/countries/pl.m3u' },
    { code: 'intl', flag: '🌍', nameRu: 'Международный', nameEn: 'International', playlistUrl: 'https://iptv-org.github.io/iptv/index.m3u' }
  ];

  var ACCENT_COLORS = {
    Blue: '#2196F3',
    Green: '#4CAF50',
    Red: '#F44336',
    Purple: '#9C27B0',
    Orange: '#FF9800',
    Pink: '#E91E63',
    Cyan: '#00BCD4'
  };

  var BADGE_COLORS = {
    Purple: '#9C27B0',
    Blue: '#2196F3',
    Green: '#4CAF50',
    Red: '#F44336',
    Orange: '#FF9800',
    Pink: '#E91E63',
    Cyan: '#00BCD4',
    Gold: '#FFD700',
    Lime: '#8BC34A'
  };

  var PANEL_COLORS = {
    Auto: ['#242424', '#2D2D2D'],
    'Dark Blue': ['#1F293D', '#2B3852'],
    Graphite: ['#282C34', '#323842'],
    'Deep Purple': ['#271F33', '#352B45'],
    Midnight: ['#152238', '#1E3150'],
    Emerald: ['#122C1E', '#1B3D2B']
  };

  var BADGE_SHAPES = [
    'Cookie', 'Clover', 'Burst', 'Scallop', 'Sunny', 'Star', 'Pill',
    'Teardrop', 'Pentagon', 'Hexagon', 'Octagon', 'Diamond', 'Square', 'Circle'
  ];

  var LIST_SIZES = [
    'SimpleList', 'CompactList', 'CompactList2', 'Standard', 'Compact', 'Large',
    'LargeCards', 'SmallCards', 'NarrowCards', 'SideBySide', 'SideBySideSmall',
    'SideBySideLarge', 'SideBySideHuge'
  ];

  var CUSTOM_THEME_PRESETS = {
    Cyberpunk: {
      enabled: true, isLightTheme: false,
      backgroundColorHex: '#0D0221', primaryColorHex: '#00F0FF',
      secondaryColorHex: '#9D4EDD', accentColorHex: '#FF007F',
      surfaceColorHex: '#1A0836', surfaceVariantColorHex: '#28104E',
      textColorHex: '#F6F7F8', secondaryTextColorHex: '#B8B2D8',
      topBarColorHex: '#260C4E', cardBorderColorHex: '#00F0FF',
      badgeColorHex: '#FF007F', cardCornerRadiusDp: 24, cardAlpha: 0.85,
      glassEffect: true, uiStyle: 'LiquidGlass', fontSize: 14,
      listSize: 'Standard', epgProgressStyle: 'Wavy', badgeShape: 'Cookie',
      badgeColor: 'Cyan', cardBadgeStyle: 'Floating Pill',
      playerGlassTint: 'Dark Glass', expressiveGlow: true, motionBlur: false,
      ambientCanvas: true, iconRotationEnabled: false,
      dynamicCategoryIcons: true, showClock: true, topBarPosition: 'Top',
      springScale: 1.08
    },
    Gold: {
      enabled: true, isLightTheme: false,
      backgroundColorHex: '#14100B', primaryColorHex: '#FFD700',
      secondaryColorHex: '#FFA000', accentColorHex: '#FF9900',
      surfaceColorHex: '#241D13', surfaceVariantColorHex: '#32281A',
      textColorHex: '#FFF8E7', secondaryTextColorHex: '#D4C4A8',
      topBarColorHex: '#302619', cardBorderColorHex: '#FFD700',
      badgeColorHex: '#FFD700', cardCornerRadiusDp: 20, cardAlpha: 0.95,
      glassEffect: false, uiStyle: 'Material3', epgProgressStyle: 'Wavy',
      badgeShape: 'Hexagon', badgeColor: 'Gold', expressiveGlow: true,
      ambientCanvas: true
    },
    Monet: {
      enabled: true, isLightTheme: false,
      backgroundColorHex: '#0F141C', primaryColorHex: '#A8C7FA',
      secondaryColorHex: '#7CACF8', accentColorHex: '#7CACF8',
      surfaceColorHex: '#1E2430', surfaceVariantColorHex: '#2A3344',
      textColorHex: '#E1E2E6', secondaryTextColorHex: '#AEB4C0',
      topBarColorHex: '#283040', cardBorderColorHex: '#A8C7FA',
      badgeColorHex: '#A8C7FA', cardCornerRadiusDp: 28, cardAlpha: 0.92,
      glassEffect: true, uiStyle: 'LiquidGlass', epgProgressStyle: 'Wavy',
      badgeShape: 'Cookie', badgeColor: 'Blue', expressiveGlow: true,
      ambientCanvas: true
    }
  };

  var RANDOM_PALETTES = [
    ['#0D0221', '#00F0FF', '#9D4EDD', '#FF007F', '#1A0836', '#28104E', '#F6F7F8', '#B8B2D8', '#260C4E'],
    ['#14100B', '#FFD700', '#FFA000', '#FF9900', '#241D13', '#32281A', '#FFF8E7', '#D4C4A8', '#302619'],
    ['#061A14', '#00FF87', '#2DD4BF', '#60EFF2', '#0F2B22', '#173D31', '#E8FFF8', '#9DD4C2', '#173E32'],
    ['#0F0C1B', '#B18CFF', '#7C3AED', '#FF6584', '#1E1833', '#2B2248', '#F2ECFF', '#C0B4DF', '#2B2248'],
    ['#1C0C0B', '#FF5E36', '#FB923C', '#FFAE00', '#2E1513', '#3F1E1B', '#FFEFEA', '#DAB8B0', '#401E1B'],
    ['#0B151F', '#82C8FF', '#38BDF8', '#50E3C2', '#152433', '#1F3448', '#EBF5FF', '#A7C4DD', '#1F3448'],
    ['#12001A', '#FF0055', '#C026D3', '#00E5FF', '#220030', '#330048', '#FFEBF2', '#D3A6BA', '#330048'],
    ['#0A1118', '#38BDF8', '#6366F1', '#818CF8', '#14202C', '#1E2F40', '#F0F9FF', '#A5C0D6', '#1E2F40'],
    ['#000000', '#39FF14', '#00E676', '#00BFA5', '#111611', '#1B241B', '#F1FFF0', '#9BC299', '#151D15'],
    ['#1A120B', '#E5B80B', '#D97706', '#F59E0B', '#2A1E13', '#3B2B1C', '#FFFBEB', '#D6C39A', '#352618'],
    ['#0D1B2A', '#E07A5F', '#F2CC8F', '#81B29A', '#1B263B', '#273752', '#F4F1DE', '#B8C4D4', '#223047'],
    ['#160F29', '#F72585', '#7209B7', '#4CC9F0', '#241942', '#32235B', '#F8F7FF', '#BEB5DB', '#2D1F52']
  ];

  function pick(arr) {
    return arr[Math.floor(Math.random() * arr.length)];
  }

  function generateRandomCustomTheme() {
    var c = pick(RANDOM_PALETTES);
    var glass = Math.random() > 0.5;
    return {
      enabled: true,
      isLightTheme: false,
      backgroundColorHex: c[0],
      primaryColorHex: c[1],
      secondaryColorHex: c[2],
      accentColorHex: c[3],
      surfaceColorHex: c[4],
      surfaceVariantColorHex: c[5],
      textColorHex: c[6],
      secondaryTextColorHex: c[7],
      topBarColorHex: c[8],
      cardBorderColorHex: c[1],
      badgeColorHex: c[3],
      cardCornerRadiusDp: pick([12, 16, 20, 24, 28, 32]),
      cardAlpha: pick([0.80, 0.86, 0.92, 0.96]),
      glassEffect: glass,
      uiStyle: glass ? 'LiquidGlass' : 'Material3',
      fontSize: pick([13, 14, 15, 16]),
      listSize: pick(['Standard', 'Compact', 'Large', 'LargeCards', 'SmallCards']),
      epgProgressStyle: pick(['Wavy', 'Glowing', 'Solid']),
      badgeShape: pick(BADGE_SHAPES),
      badgeColor: pick(Object.keys(BADGE_COLORS)),
      cardBadgeStyle: pick(['Floating Pill', 'Compact']),
      playerGlassTint: pick(['Dark Glass', 'Accent Tint']),
      expressiveGlow: Math.random() > 0.3,
      motionBlur: Math.random() < 0.35,
      ambientCanvas: Math.random() < 0.8,
      iconRotationEnabled: Math.random() < 0.25,
      dynamicCategoryIcons: true,
      showClock: true,
      topBarPosition: pick(['Top', 'Top', 'Top', 'Bottom', 'Left']),
      springScale: pick([1.04, 1.06, 1.08, 1.10])
    };
  }

  function isKitTvPlaylist(name, url, id) {
    var n = String(name || '').toLowerCase();
    var u = String(url || '').toLowerCase();
    return id === 'kittv-default' || n.indexOf('kittv') !== -1 || u.indexOf('kittv') !== -1;
  }

  function buildXtreamM3uUrl(server, username, pass, output) {
    var cleanServer = String(server || '').trim().replace(/\/+$/, '');
    var baseUrl = /^https?:\/\//i.test(cleanServer) ? cleanServer : ('http://' + cleanServer);
    var outFormat = String(output || 'ts').trim().toLowerCase() === 'm3u8' ? 'm3u8' : 'ts';
    return baseUrl + '/get.php?username=' + encodeURIComponent(String(username || '').trim()) +
      '&password=' + encodeURIComponent(String(pass || '').trim()) +
      '&type=m3u_plus&output=' + outFormat;
  }

  function shouldUpdate(enabled, lastUpdatedTime, autoUpdateInterval, isAppLaunch, now) {
    if (!enabled) return false;
    if (!lastUpdatedTime) return true;
    var elapsed = (now || Date.now()) - lastUpdatedTime;
    switch (autoUpdateInterval) {
      case 'On launch': return !!isAppLaunch;
      case '15 min': return elapsed >= 15 * 60 * 1000;
      case '30 min': return elapsed >= 30 * 60 * 1000;
      case '1 hour': return elapsed >= 60 * 60 * 1000;
      case '12 hours': return elapsed >= 12 * 60 * 60 * 1000;
      case '24 hours':
      case '1 day': return elapsed >= 24 * 60 * 60 * 1000;
      case '2 days': return elapsed >= 2 * 24 * 60 * 60 * 1000;
      case '7 days': return elapsed >= 7 * 24 * 60 * 60 * 1000;
      default: return false;
    }
  }

  var BackExitPolicy = {
    DEFAULT_BEHAVIOR: 'Double press to exit',
    onBack: function (behavior, now, state) {
      state = state || { firstPressAt: null, lastPressAt: null };
      if (behavior === 'Exit') {
        return { action: 'EXIT', state: { firstPressAt: null, lastPressAt: null } };
      }
      if (behavior === 'Confirm' || behavior === 'Double press to exit') {
        if (state.lastPressAt !== null && now - state.lastPressAt < 400) {
          return { action: 'IGNORE', state: { firstPressAt: state.firstPressAt, lastPressAt: now } };
        }
        if (state.firstPressAt !== null && now - state.firstPressAt <= 1500) {
          return { action: 'EXIT', state: { firstPressAt: null, lastPressAt: null } };
        }
        return { action: 'PROMPT', state: { firstPressAt: now, lastPressAt: now } };
      }
      return { action: 'IGNORE', state: state };
    }
  };

  function simpleHash(str) {
    var h1 = 0xdeadbeef ^ str.length;
    var h2 = 0x41c6ce57 ^ str.length;
    for (var i = 0; i < str.length; i++) {
      var ch = str.charCodeAt(i);
      h1 = Math.imul(h1 ^ ch, 2654435761);
      h2 = Math.imul(h2 ^ ch, 1597334677);
    }
    h1 = Math.imul(h1 ^ (h1 >>> 16), 2246822507) ^ Math.imul(h2 ^ (h2 >>> 13), 3266489909);
    h2 = Math.imul(h2 ^ (h2 >>> 16), 2246822507) ^ Math.imul(h1 ^ (h1 >>> 13), 3266489909);
    return 'fh:' + (4294967296 * (2097151 & h2) + (h1 >>> 0)).toString(16);
  }

  function hashPin(pin) {
    var raw = 'openiptv-pin-v1:' + String(pin || '');
    if (global.crypto && global.crypto.subtle && global.TextEncoder) {
      return global.crypto.subtle.digest('SHA-256', new global.TextEncoder().encode(raw)).then(function (buf) {
        var bytes = new Uint8Array(buf);
        var hex = '';
        for (var i = 0; i < bytes.length; i++) {
          hex += ('0' + bytes[i].toString(16)).slice(-2);
        }
        return 'sha256:' + hex;
      }).catch(function () {
        return simpleHash(raw);
      });
    }
    return Promise.resolve(simpleHash(raw));
  }

  function verifyPin(input, stored) {
    if (!stored) return Promise.resolve(true);
    if (stored.indexOf('sha256:') === 0 || stored.indexOf('fh:') === 0) {
      return hashPin(input).then(function (h) { return h === stored; });
    }
    return Promise.resolve(String(input) === String(stored));
  }

  var DEFAULT_SETTINGS = {
    language: 'system',
    theme_mode: 'Dark',
    accent_color: 'Blue',
    panel_color: 'Auto',
    ui_style: 'Material3',
    liquid_glass_type: 'Soft',
    font_size: 18,
    list_size: 'Standard',
    show_clock: true,
    clock_position: 'Top right',
    top_bar_position: 'Top',
    dynamic_category_icons: true,
    show_folder_header_and_back: true,
    expressive_glow: true,
    motion_blur: false,
    ambient_canvas: true,
    icon_rotation_enabled: true,
    card_corner_radius: 22,
    spring_scale: 1.08,
    epg_progress_style: 'Wavy',
    player_glass_tint: 'Dark Glass',
    card_badge_style: 'Floating Pill',
    badge_shape: 'Cookie',
    badge_color: 'Purple',
    custom_theme_json: '',

    // Player
    auto_start_last: false,
    auto_fallback_streams: false,
    full_screen_by_default: true,
    reload_stream_on_toggle: false,
    aspect_ratio_mode: '16:9',
    buffering_level: 'Standard',
    auto_hide_timeout: 4,
    sleep_timer_minutes: 0,
    catchup_mode: 'Auto',
    show_source: false,
    show_resolution: true,
    show_fps: false,
    show_codecs: false,
    show_bitrate: false,
    resolution_format: 'Labels',

    // Categories & Nav
    category_display_mode: 'Folders',
    group_sort_order: 'Provider',
    show_channel_numbers: true,
    enable_channel_preview: false,
    enable_preview_audio: false,
    hide_playlist_url: true,
    back_behavior: 'Double press to exit',
    msx_start_url: 'http://msx.benzac.de',
    epg_update_interval: 'On launch',
    cors_proxy: '',

    // State
    onboarding_country_selected: false,
    selected_country_code: 'ru',
    last_channel_url: '',
    parental_pin: ''
  };

  function generateUuid() {
    if (global.crypto && typeof global.crypto.randomUUID === 'function') {
      return global.crypto.randomUUID();
    }
    return 'id-' + Date.now().toString(36) + '-' + Math.random().toString(36).slice(2, 10);
  }

  function formatDurationShort(ms) {
    if (!ms || ms <= 0) return '';
    var mins = Math.floor(ms / 60000);
    if (mins < 60) return mins + ' ' + global.tr('мин');
    var h = Math.floor(mins / 60);
    var m = mins % 60;
    return h + 'ч ' + (m > 0 ? m + 'м' : '');
  }

  function formatTimeHHMM(ms) {
    var d = new Date(ms);
    return ('0' + d.getHours()).slice(-2) + ':' + ('0' + d.getMinutes()).slice(-2);
  }

  function formatDateDDMM(ms) {
    var d = new Date(ms);
    return ('0' + d.getDate()).slice(-2) + '.' + ('0' + (d.getMonth() + 1)).slice(-2);
  }

  global.OpenIPTVModels = {
    APP_VERSION: APP_VERSION,
    TELEGRAM_URL: TELEGRAM_URL,
    GITHUB_URL: GITHUB_URL,
    GITHUB_RELEASES_API: GITHUB_RELEASES_API,
    DEFAULT_PLAYLISTS: DEFAULT_PLAYLISTS,
    DEFAULT_EPG_SOURCES: DEFAULT_EPG_SOURCES,
    AVAILABLE_COUNTRIES: AVAILABLE_COUNTRIES,
    ACCENT_COLORS: ACCENT_COLORS,
    BADGE_COLORS: BADGE_COLORS,
    PANEL_COLORS: PANEL_COLORS,
    BADGE_SHAPES: BADGE_SHAPES,
    LIST_SIZES: LIST_SIZES,
    CUSTOM_THEME_PRESETS: CUSTOM_THEME_PRESETS,
    DEFAULT_SETTINGS: DEFAULT_SETTINGS,
    generateRandomCustomTheme: generateRandomCustomTheme,
    isKitTvPlaylist: isKitTvPlaylist,
    buildXtreamM3uUrl: buildXtreamM3uUrl,
    shouldUpdate: shouldUpdate,
    BackExitPolicy: BackExitPolicy,
    hashPin: hashPin,
    verifyPin: verifyPin,
    generateUuid: generateUuid,
    formatDurationShort: formatDurationShort,
    formatTimeHHMM: formatTimeHHMM,
    formatDateDDMM: formatDateDDMM
  };
})(window);
