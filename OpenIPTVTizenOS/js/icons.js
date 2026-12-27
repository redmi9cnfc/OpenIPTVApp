/* OpenIPTV TizenOS - Crisp offline Material Rounded inline SVG icons */
(function (global) {
  'use strict';

  var PATHS = {
    search: '<circle cx="11" cy="11" r="7" fill="none" stroke="currentColor" stroke-width="2.2"/><path d="m20 20-3.5-3.5" stroke="currentColor" stroke-width="2.2" stroke-linecap="round"/>',
    refresh: '<path d="M20 12a8 8 0 1 1-2.3-5.6L20 8.5M20 4v4.5h-4.5" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"/>',
    settings: '<circle cx="12" cy="12" r="3" fill="none" stroke="currentColor" stroke-width="2"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 1 1-4 0v-.09a1.65 1.65 0 0 0-1-1.51 1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 1 1 0-4h.09a1.65 1.65 0 0 0 1.51-1 1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33h.01a1.65 1.65 0 0 0 1-1.51V3a2 2 0 1 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82v.01a1.65 1.65 0 0 0 1.51 1H21a2 2 0 1 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round"/>',
    folder: '<path d="M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V7z" fill="currentColor" fill-opacity="0.18" stroke="currentColor" stroke-width="2" stroke-linejoin="round"/>',
    chips: '<rect x="3" y="6" width="8" height="4" rx="2" fill="currentColor"/><rect x="13" y="6" width="8" height="4" rx="2" fill="currentColor" opacity="0.7"/><rect x="3" y="14" width="12" height="4" rx="2" fill="currentColor" opacity="0.7"/>',
    tabs: '<rect x="3" y="5" width="18" height="14" rx="2" fill="none" stroke="currentColor" stroke-width="2"/><path d="M3 10h18M9 5v5M15 5v5" stroke="currentColor" stroke-width="2"/>',
    list: '<path d="M8 6h13M8 12h13M8 18h13M3 6h.01M3 12h.01M3 18h.01" stroke="currentColor" stroke-width="2.4" stroke-linecap="round"/>',
    sidebar: '<rect x="3" y="4" width="18" height="16" rx="2" fill="none" stroke="currentColor" stroke-width="2"/><path d="M9 4v16" stroke="currentColor" stroke-width="2"/>',
    epgSearch: '<path d="M3 6h11M3 12h8M3 18h6" stroke="currentColor" stroke-width="2.2" stroke-linecap="round"/><circle cx="16.5" cy="14.5" r="3.5" fill="none" stroke="currentColor" stroke-width="2"/><path d="m19 17 2.5 2.5" stroke="currentColor" stroke-width="2" stroke-linecap="round"/>',
    chevronDown: '<path d="m6 9 6 6 6-6" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"/>',
    chevronRight: '<path d="m9 6 6 6-6 6" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"/>',
    arrowBack: '<path d="M19 12H5m6-6-6 6 6 6" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"/>',
    close: '<path d="M6 6l12 12M18 6 6 18" stroke="currentColor" stroke-width="2.4" stroke-linecap="round"/>',
    play: '<path d="M7 5.5v13l11-6.5z" fill="currentColor"/>',
    pause: '<rect x="6.5" y="5" width="4" height="14" rx="1.2" fill="currentColor"/><rect x="13.5" y="5" width="4" height="14" rx="1.2" fill="currentColor"/>',
    prev: '<path d="M6 5v14M18 6l-9 6 9 6z" fill="currentColor" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round"/>',
    next: '<path d="M18 5v14M6 6l9 6-9 6z" fill="currentColor" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round"/>',
    star: '<path d="m12 3 2.7 5.5 6.1.9-4.4 4.3 1 6.1L12 16.9 6.6 19.8l1-6.1-4.4-4.3 6.1-.9z" fill="currentColor"/>',
    starOutline: '<path d="m12 3 2.7 5.5 6.1.9-4.4 4.3 1 6.1L12 16.9 6.6 19.8l1-6.1-4.4-4.3 6.1-.9z" fill="none" stroke="currentColor" stroke-width="2" stroke-linejoin="round"/>',
    heart: '<path d="M12 20s-7.5-4.7-9-9.5C1.9 7.2 4.3 4 7.5 4c2 0 3.6 1.1 4.5 2.7C12.9 5.1 14.5 4 16.5 4c3.2 0 5.6 3.2 4.5 6.5C19.5 15.3 12 20 12 20z" fill="currentColor"/>',
    pin: '<path d="M15 4v5l2 2v2h-4v7l-1 1-1-1v-7H7v-2l2-2V4h6z" fill="currentColor"/>',
    lock: '<rect x="5" y="11" width="14" height="9" rx="2" fill="currentColor" fill-opacity="0.2" stroke="currentColor" stroke-width="2"/><path d="M8 11V8a4 4 0 0 1 8 0v3" fill="none" stroke="currentColor" stroke-width="2"/>',
    history: '<path d="M3 12a9 9 0 1 0 3-6.7L3 8m0-5v5h5m4-1v5l3 2" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"/>',
    apps: '<rect x="4" y="4" width="6" height="6" rx="1.5" fill="currentColor"/><rect x="14" y="4" width="6" height="6" rx="1.5" fill="currentColor"/><rect x="4" y="14" width="6" height="6" rx="1.5" fill="currentColor"/><rect x="14" y="14" width="6" height="6" rx="1.5" fill="currentColor"/>',
    tv: '<rect x="3" y="5" width="18" height="12" rx="2" fill="none" stroke="currentColor" stroke-width="2"/><path d="M8 21h8M12 17v4" stroke="currentColor" stroke-width="2" stroke-linecap="round"/>',
    movie: '<rect x="3" y="5" width="18" height="14" rx="2" fill="none" stroke="currentColor" stroke-width="2"/><path d="M7 5v14M17 5v14M3 9.5h4M17 9.5h4M3 14.5h4M17 14.5h4" stroke="currentColor" stroke-width="1.8"/>',
    sport: '<circle cx="12" cy="12" r="9" fill="none" stroke="currentColor" stroke-width="2"/><polygon points="12,7 16,10 14.5,15 9.5,15 8,10" fill="currentColor" fill-opacity="0.3" stroke="currentColor" stroke-width="1.6"/>',
    music: '<path d="M9 18V6l11-2v12" fill="none" stroke="currentColor" stroke-width="2" stroke-linejoin="round"/><circle cx="6.5" cy="18" r="2.5" fill="currentColor"/><circle cx="17.5" cy="16" r="2.5" fill="currentColor"/>',
    news: '<rect x="3" y="5" width="18" height="14" rx="2" fill="none" stroke="currentColor" stroke-width="2"/><path d="M7 9h6M7 13h10M7 16h7" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/>',
    kids: '<circle cx="12" cy="12" r="9" fill="none" stroke="currentColor" stroke-width="2"/><circle cx="9" cy="10" r="1.3" fill="currentColor"/><circle cx="15" cy="10" r="1.3" fill="currentColor"/><path d="M8.5 14.5c1 2 6 2 7 0" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"/>',
    science: '<path d="M9 3h6M10 3v5l-5 9a2 2 0 0 0 1.8 3h10.4a2 2 0 0 0 1.8-3l-5-9V3" fill="none" stroke="currentColor" stroke-width="2" stroke-linejoin="round"/>',
    globe: '<circle cx="12" cy="12" r="9" fill="none" stroke="currentColor" stroke-width="2"/><ellipse cx="12" cy="12" rx="4" ry="9" fill="none" stroke="currentColor" stroke-width="1.8"/><path d="M3 12h18" stroke="currentColor" stroke-width="1.8"/>',
    radio: '<rect x="3" y="8" width="18" height="12" rx="2" fill="none" stroke="currentColor" stroke-width="2"/><path d="m7 8 10-4" stroke="currentColor" stroke-width="2" stroke-linecap="round"/><circle cx="9" cy="14" r="2.5" fill="currentColor"/>',
    games: '<rect x="3" y="8" width="18" height="10" rx="5" fill="none" stroke="currentColor" stroke-width="2"/><path d="M8 11v4M6 13h4M15.5 12h.01M18 14h.01" stroke="currentColor" stroke-width="2" stroke-linecap="round"/>',
    food: '<path d="M6 3v7a3 3 0 0 0 3 3v8M12 3v18M17 3v6a2 2 0 0 0 2 2h0V3" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"/>',
    edu: '<path d="m12 4 10 5-10 5L2 9l10-5zm-6 7v5c0 1.7 2.7 3 6 3s6-1.3 6-3v-5" fill="none" stroke="currentColor" stroke-width="2" stroke-linejoin="round"/>',
    fun: '<path d="M4 20 10 8l6 6-12 6zM15 4v2M19 6l-1.5 1.5M20 11h-2" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>',
    youtube: '<rect x="2.5" y="5.5" width="19" height="13" rx="3.5" fill="currentColor"/><path d="m10 9 5.5 3-5.5 3z" fill="#fff"/>',
    rutube: '<rect x="3" y="5" width="18" height="14" rx="3" fill="none" stroke="currentColor" stroke-width="2"/><path d="m10 9 5 3-5 3z" fill="currentColor"/>',
    palette: '<path d="M12 3a9 9 0 1 0 0 18c1.1 0 2-.9 2-2 0-.5-.2-1-.5-1.3-.3-.4-.5-.8-.5-1.2 0-1.1.9-2 2-2h2.3A3.7 3.7 0 0 0 21 10.8C21 6.5 17 3 12 3z" fill="none" stroke="currentColor" stroke-width="2"/><circle cx="7.5" cy="11" r="1.2" fill="currentColor"/><circle cx="10.5" cy="7.5" r="1.2" fill="currentColor"/><circle cx="15" cy="7.5" r="1.2" fill="currentColor"/>',
    remote: '<rect x="7" y="2.5" width="10" height="19" rx="3" fill="none" stroke="currentColor" stroke-width="2"/><circle cx="12" cy="8.5" r="2" fill="currentColor"/><path d="M10 14h4M10 17h4" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/>',
    category: '<rect x="3" y="3" width="8" height="8" rx="2" fill="none" stroke="currentColor" stroke-width="2"/><circle cx="17" cy="7" r="4" fill="none" stroke="currentColor" stroke-width="2"/><path d="m7 13 4.5 8h-9z" fill="none" stroke="currentColor" stroke-width="2" stroke-linejoin="round"/><rect x="13" y="13" width="8" height="8" rx="2" fill="none" stroke="currentColor" stroke-width="2"/>',
    nav: '<path d="M12 3 4 21l8-4 8 4z" fill="none" stroke="currentColor" stroke-width="2" stroke-linejoin="round"/>',
    backup: '<path d="M7 18a4 4 0 0 1-.8-7.9A5.5 5.5 0 0 1 17 9a4 4 0 0 1 1 7.9M12 12v8m0-8-3 3m3-3 3 3" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>',
    info: '<circle cx="12" cy="12" r="9" fill="none" stroke="currentColor" stroke-width="2"/><path d="M12 11v5M12 8h.01" stroke="currentColor" stroke-width="2.2" stroke-linecap="round"/>',
    plus: '<path d="M12 5v14M5 12h14" stroke="currentColor" stroke-width="2.4" stroke-linecap="round"/>',
    trash: '<path d="M4 7h16M9 7V5a1 1 0 0 1 1-1h4a1 1 0 0 1 1 1v2m-8 0 1 12a2 2 0 0 0 2 2h4a2 2 0 0 0 2-2l1-12" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>',
    audio: '<path d="M11 5 6 9H3v6h3l5 4V5zM15.5 8.5a5 5 0 0 1 0 7M18.5 5.5a9 9 0 0 1 0 13" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>',
    mute: '<path d="M11 5 6 9H3v6h3l5 4V5zM16 9l5 6m0-6-5 6" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>',
    aspect: '<rect x="3" y="5" width="18" height="14" rx="2" fill="none" stroke="currentColor" stroke-width="2"/><path d="M7 9h3M7 9v3M17 15h-3M17 15v-3" stroke="currentColor" stroke-width="2" stroke-linecap="round"/>',
    subtitles: '<rect x="3" y="5" width="18" height="14" rx="2" fill="none" stroke="currentColor" stroke-width="2"/><path d="M7 13h4M13 13h4M7 16h7" stroke="currentColor" stroke-width="2" stroke-linecap="round"/>',
    speed: '<path d="M4 17a8 8 0 1 1 16 0M12 13l4-4" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"/>',
    live: '<circle cx="12" cy="12" r="3" fill="currentColor"/><path d="M7.8 7.8a6 6 0 0 0 0 8.4m8.4-8.4a6 6 0 0 1 0 8.4M4.9 4.9a10 10 0 0 0 0 14.2m14.2-14.2a10 10 0 0 1 0 14.2" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round"/>',
    sleep: '<path d="M20 14.5A8.5 8.5 0 0 1 9.5 4 7 7 0 1 0 20 14.5z" fill="none" stroke="currentColor" stroke-width="2" stroke-linejoin="round"/>',
    telegram: '<path d="M21 4 3 11l6.5 2.5L17 8l-5.5 7 6.5 5z" fill="none" stroke="currentColor" stroke-width="2" stroke-linejoin="round"/>',
    code: '<path d="m8 8-5 4 5 4M16 8l5 4-5 4M14 5l-4 14" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>',
    update: '<path d="M12 3v12m0 0-4-4m4 4 4-4M4 19h16" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"/>',
    menu: '<circle cx="12" cy="6" r="1.8" fill="currentColor"/><circle cx="12" cy="12" r="1.8" fill="currentColor"/><circle cx="12" cy="18" r="1.8" fill="currentColor"/>',
    check: '<path d="m5 12 4.5 4.5L19 7" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"/>',
    file: '<path d="M14 3H6a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V9z" fill="none" stroke="currentColor" stroke-width="2" stroke-linejoin="round"/><path d="M14 3v6h6" fill="none" stroke="currentColor" stroke-width="2"/>',
    external: '<path d="M14 4h6v6M20 4l-9 9M18 14v5a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V7a1 1 0 0 1 1-1h5" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>'
  };

  function svgIcon(name, size, cls) {
    var body = PATHS[name] || PATHS.tv;
    var s = size || 22;
    return '<svg class="' + (cls || 'icon') + '" width="' + s + '" height="' + s + '" viewBox="0 0 24 24" aria-hidden="true">' + body + '</svg>';
  }

  /* Material 3 Expressive Badge Shape SVG Path generator (all 14 shapes from ExpressiveShapesAndCanvas.kt) */
  function badgeShapeSvg(shapeName, color, size) {
    var s = size || 44;
    var c = s / 2;
    var r = s * 0.46;
    var name = String(shapeName || 'Cookie').toLowerCase();
    var el = '';
    if (name === 'circle' || name === 'круг') {
      el = '<circle cx="' + c + '" cy="' + c + '" r="' + r + '" fill="' + color + '"/>';
    } else if (name === 'square' || name === 'квадрат') {
      var sq = r * 2;
      el = '<rect x="' + (c - r) + '" y="' + (c - r) + '" width="' + sq + '" height="' + sq + '" rx="' + (r * 0.45) + '" fill="' + color + '"/>';
    } else if (name === 'pill' || name === 'капсула') {
      el = '<rect x="' + (c - r) + '" y="' + (c - r * 0.72) + '" width="' + (r * 2) + '" height="' + (r * 1.44) + '" rx="' + (r * 0.72) + '" fill="' + color + '"/>';
    } else if (name === 'teardrop' || name === 'капля') {
      var d = 'M' + c + ' ' + (c - r) +
        ' C' + (c + r) + ' ' + (c - r * 0.5) + ' ' + (c + r) + ' ' + (c + r) + ' ' + c + ' ' + (c + r) +
        ' C' + (c - r) + ' ' + (c + r) + ' ' + (c - r) + ' ' + (c - r * 0.5) + ' ' + c + ' ' + (c - r) + 'Z';
      el = '<path d="' + d + '" fill="' + color + '"/>';
    } else if (name === 'diamond' || name === 'ромб' || name === 'pentagon' || name === 'пятиугольник' ||
      name === 'hexagon' || name === 'шестиугольник' || name === 'octagon' || name === 'восьмиугольник' ||
      name === 'star' || name === 'звезда' || name === 'burst' || name === 'вспышка') {
      var sides = 4;
      if (name === 'pentagon' || name === 'пятиугольник') sides = 5;
      else if (name === 'hexagon' || name === 'шестиугольник') sides = 6;
      else if (name === 'octagon' || name === 'восьмиугольник') sides = 8;
      else if (name === 'star' || name === 'звезда') sides = 10;
      else if (name === 'burst' || name === 'вспышка') sides = 24;
      var pts = [];
      for (var i = 0; i < sides; i++) {
        var ang = ((i * 360 / sides) - 90) * Math.PI / 180;
        var rad = r;
        if ((name === 'star' || name === 'звезда') && i % 2 !== 0) rad = r * 0.52;
        else if ((name === 'burst' || name === 'вспышка') && i % 2 !== 0) rad = r * 0.76;
        pts.push((c + rad * Math.cos(ang)).toFixed(2) + ',' + (c + rad * Math.sin(ang)).toFixed(2));
      }
      el = '<polygon points="' + pts.join(' ') + '" fill="' + color + '"/>';
    } else {
      // Sine / Cookie / Clover / Scallop / Sunny
      var waves = 10;
      var amp = r * 0.09;
      if (name === 'clover' || name === 'клевер') { waves = 4; amp = r * 0.14; }
      else if (name === 'scallop' || name === 'волна') { waves = 8; amp = r * 0.10; }
      else if (name === 'sunny' || name === 'солнце') { waves = 8; amp = r * 0.17; }
      var pathPts = [];
      var steps = 96;
      for (var j = 0; j <= steps; j++) {
        var a = (j / steps) * Math.PI * 2;
        var rr = (r - amp) + Math.sin(a * waves) * amp;
        var x = c + rr * Math.cos(a);
        var y = c + rr * Math.sin(a);
        pathPts.push((j === 0 ? 'M' : 'L') + x.toFixed(2) + ' ' + y.toFixed(2));
      }
      el = '<path d="' + pathPts.join('') + 'Z" fill="' + color + '"/>';
    }
    return '<svg class="badge-shape-svg" width="' + s + '" height="' + s + '" viewBox="0 0 ' + s + ' ' + s + '" aria-hidden="true">' + el + '</svg>';
  }

  global.OpenIPTVIcons = {
    svg: svgIcon,
    badgeShapeSvg: badgeShapeSvg
  };
})(window);
