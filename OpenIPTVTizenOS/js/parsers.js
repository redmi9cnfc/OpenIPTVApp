/* OpenIPTV TizenOS - M3uParser, XmlTvParser, EpgMatcher, CatchupUrlBuilder, CategoryIconResolver */
(function (global) {
  'use strict';

  /* ==================== M3U Parser (port of M3uParser.kt) ==================== */
  function findExtInfTitleComma(line) {
    var activeQuote = null;
    var lastComma = -1;
    for (var i = 0; i < line.length; i++) {
      var ch = line[i];
      if (activeQuote !== null) {
        if (ch === activeQuote) activeQuote = null;
      } else {
        if (ch === '"' || ch === "'") activeQuote = ch;
        else if (ch === ',') lastComma = i;
      }
    }
    return lastComma;
  }

  function scanAttributes(line, onAttr) {
    var i = 0;
    var len = line.length;
    while (i < len) {
      var eq = line.indexOf('=', i);
      if (eq === -1) break;
      var keyStart = eq - 1;
      while (keyStart >= i && !/\s/.test(line[keyStart]) && line[keyStart] !== ',') {
        keyStart--;
      }
      var key = line.substring(keyStart + 1, eq).trim();
      var valStart = eq + 1;
      if (valStart >= len || !key) {
        i = eq + 1;
        continue;
      }
      var firstChar = line[valStart];
      if (firstChar === '"' || firstChar === "'") {
        var valEnd = line.indexOf(firstChar, valStart + 1);
        if (valEnd !== -1) {
          onAttr(key, line.substring(valStart + 1, valEnd));
          i = valEnd + 1;
        } else {
          break;
        }
      } else {
        var m = line.substring(valStart).match(/[ ,>]/);
        if (m) {
          var endIdx = valStart + m.index;
          onAttr(key, line.substring(valStart, endIdx));
          i = endIdx + 1;
        } else {
          onAttr(key, line.substring(valStart));
          break;
        }
      }
    }
  }

  function addEpgUrls(raw, set) {
    String(raw || '').split(/[,;]/).forEach(function (u) {
      var clean = u.trim();
      if (/^https?:\/\//i.test(clean)) set[clean] = true;
    });
  }

  var M3uParser = {
    parseWithEpg: function (text) {
      var lines = String(text || '').replace(/\r/g, '').split('\n');
      var channels = [];
      var epgSet = {};
      var total = 0;

      var defaultCatchup = null;
      var defaultCatchupSource = null;
      var defaultCatchupDays = null;

      var currentName = '';
      var currentLogo = '';
      var currentCategory = '';
      var currentEpgId = '';
      var currentTvgName = '';
      var currentCatchup = null;
      var currentCatchupSource = null;
      var currentCatchupDays = null;

      for (var i = 0; i < lines.length; i++) {
        var trimmed = lines[i].replace(/\uFEFF/g, '').trim();
        if (!trimmed) continue;
        var lower = trimmed.toLowerCase();

        if (lower.indexOf('#extm3u') === 0) {
          scanAttributes(trimmed, function (k, v) {
            var kl = k.toLowerCase();
            if (kl === 'url-tvg' || kl === 'x-tvg-url') addEpgUrls(v, epgSet);
            else if (kl === 'catchup' || kl === 'catchup-type') defaultCatchup = v;
            else if (kl === 'catchup-source') defaultCatchupSource = v;
            else if (kl === 'catchup-days' || kl === 'tvg-rec' || kl === 'timeshift') {
              var d = parseInt(v, 10);
              if (!isNaN(d) && d > 0) defaultCatchupDays = d;
            }
          });
        } else if (lower.indexOf('#extinf:') === 0 || lower.indexOf('#extinf ') === 0) {
          var commaIdx = findExtInfTitleComma(trimmed);
          currentName = commaIdx !== -1 ? trimmed.substring(commaIdx + 1).trim() : '';
          var header = commaIdx !== -1 ? trimmed.substring(0, commaIdx) : trimmed;
          scanAttributes(header, function (k, v) {
            var kl = k.toLowerCase();
            if (kl === 'tvg-logo') currentLogo = v;
            else if (kl === 'group-title') currentCategory = v;
            else if (kl === 'tvg-id') currentEpgId = v;
            else if (kl === 'tvg-name') currentTvgName = v;
            else if (kl === 'catchup' || kl === 'catchup-type') currentCatchup = v;
            else if (kl === 'catchup-source') currentCatchupSource = v;
            else if (kl === 'catchup-days' || kl === 'tvg-rec' || kl === 'timeshift') {
              var days = parseInt(v, 10);
              if (!isNaN(days)) currentCatchupDays = days;
            }
          });
        } else if (lower.indexOf('#extgrp:') === 0) {
          var grp = trimmed.substring(8).trim();
          if (grp) currentCategory = grp;
        } else if (trimmed[0] !== '#') {
          var streamUrl = trimmed;
          if (/^https?:\/\//i.test(streamUrl) || /^rtsp:\/\//i.test(streamUrl) || /^udp:\/\//i.test(streamUrl) || /^mms:\/\//i.test(streamUrl) || streamUrl.indexOf('://') !== -1) {
            total++;
            var resDays = currentCatchupDays !== null ? currentCatchupDays : defaultCatchupDays;
            var resSrc = currentCatchupSource || defaultCatchupSource;
            var resCatchup = currentCatchup || defaultCatchup || ((resDays && resDays > 0) || resSrc ? 'default' : null);
            channels.push({
              name: currentName || ('Channel ' + total),
              url: streamUrl,
              logoUrl: currentLogo || null,
              category: currentCategory || 'Other',
              epgId: currentEpgId || null,
              tvgName: currentTvgName || null,
              catchup: resCatchup,
              catchupSource: resSrc || null,
              catchupDays: resDays || null,
              customOrder: total - 1
            });
          }
          currentName = '';
          currentLogo = '';
          currentCategory = '';
          currentEpgId = '';
          currentTvgName = '';
          currentCatchup = null;
          currentCatchupSource = null;
          currentCatchupDays = null;
        }
      }

      return { channels: channels, epgUrls: Object.keys(epgSet) };
    }
  };

  /* ==================== EPG Matcher (port of EpgMatcher.kt) ==================== */
  var TRANSLIT_MAP = {
    'а': 'a', 'б': 'b', 'в': 'v', 'г': 'g', 'д': 'd',
    'е': 'e', 'ё': 'yo', 'ж': 'zh', 'з': 'z', 'и': 'i',
    'й': 'y', 'к': 'k', 'л': 'l', 'м': 'm', 'н': 'n',
    'о': 'o', 'п': 'p', 'р': 'r', 'с': 's', 'т': 't',
    'у': 'u', 'ф': 'f', 'х': 'kh', 'ц': 'ts', 'ч': 'ch',
    'ш': 'sh', 'щ': 'shch', 'ъ': '', 'ы': 'y', 'ь': '',
    'э': 'e', 'ю': 'yu', 'я': 'ya'
  };

  var RE_BRACKETS = /\[[^\]]*\]/g;
  var RE_PARENS = /\([^)]*\)/g;
  var RE_LANG_PREFIX = /\b(ru|pl|de|ua|by|uz|kz|en|fr|it|es|tr|ro|bg|cz|sk|hu)\s*:/gi;
  var RE_QUALITY = /\b(fhd|uhd|4k|8k|hd|sd|hevc|h[ .]?265|50fps|60fps|1080p|720p|576p|vip|premium|orig|50|60|\+[1-9])\b/gi;
  var RE_NON_ALNUM = /[^a-z0-9а-яё]+/gi;

  function cleanName(raw) {
    if (!raw) return '';
    return String(raw).toLowerCase()
      .replace(RE_BRACKETS, ' ')
      .replace(RE_PARENS, ' ')
      .replace(RE_LANG_PREFIX, ' ')
      .replace(RE_QUALITY, ' ')
      .replace(RE_NON_ALNUM, '')
      .trim();
  }

  function transliterate(text) {
    var s = String(text || '').toLowerCase();
    var out = '';
    for (var i = 0; i < s.length; i++) {
      var ch = s[i];
      out += TRANSLIT_MAP[ch] !== undefined ? TRANSLIT_MAP[ch] : ch;
    }
    return out;
  }

  function activeProgram(programs, now) {
    if (!programs || !programs.length) return null;
    for (var i = 0; i < programs.length; i++) {
      var p = programs[i];
      if (now >= p.startTime && now < p.endTime) return p;
    }
    return null;
  }

  function findProgramsForChannel(channel, index) {
    if (!channel || !index) return [];
    var candidates = [];
    if (channel.epgId) candidates.push(channel.epgId);
    if (channel.tvgName) candidates.push(channel.tvgName);
    if (channel.name) candidates.push(channel.name);

    for (var i = 0; i < candidates.length; i++) {
      var raw = String(candidates[i]).toLowerCase().trim();
      if (index.exact[raw]) return index.exact[raw];
      var cl = cleanName(raw);
      if (cl && index.clean[cl]) return index.clean[cl];
      var tr = transliterate(cl);
      if (tr && index.translit[tr]) return index.translit[tr];
    }
    return [];
  }

  var EpgMatcher = {
    cleanName: cleanName,
    transliterate: transliterate,
    buildIndex: function (programs, channelNamesMap) {
      var exact = Object.create(null);
      var clean = Object.create(null);
      var translit = Object.create(null);

      function addTo(map, key, prog) {
        if (!key) return;
        if (!map[key]) map[key] = [];
        map[key].push(prog);
      }

      for (var i = 0; i < programs.length; i++) {
        var p = programs[i];
        var idKey = String(p.channelId || '').toLowerCase().trim();
        addTo(exact, idKey, p);
        var cl = cleanName(idKey);
        if (cl) {
          addTo(clean, cl, p);
          var tr = transliterate(cl);
          if (tr) addTo(translit, tr, p);
        }
        var names = channelNamesMap && channelNamesMap[idKey];
        if (names && names.length) {
          for (var j = 0; j < names.length; j++) {
            var nk = String(names[j]).toLowerCase().trim();
            addTo(exact, nk, p);
            var ncl = cleanName(nk);
            if (ncl) {
              addTo(clean, ncl, p);
              var ntr = transliterate(ncl);
              if (ntr) addTo(translit, ntr, p);
            }
          }
        }
      }

      Object.keys(exact).forEach(function (k) {
        exact[k].sort(function (a, b) { return a.startTime - b.startTime; });
      });
      return { exact: exact, clean: clean, translit: translit };
    },
    findProgramForChannel: function (channel, index, now) {
      if (!channel || !index) return null;
      now = now || Date.now();
      var candidates = [];
      if (channel.epgId) candidates.push(channel.epgId);
      if (channel.tvgName) candidates.push(channel.tvgName);
      if (channel.name) candidates.push(channel.name);

      for (var i = 0; i < candidates.length; i++) {
        var key = String(candidates[i]).toLowerCase().trim();
        var m = activeProgram(index.exact[key], now);
        if (m) return m;
        var cl = cleanName(key);
        if (cl) {
          m = activeProgram(index.clean[cl], now);
          if (m) return m;
          var tr = transliterate(cl);
          if (tr) {
            m = activeProgram(index.translit[tr], now);
            if (m) return m;
          }
        }
      }
      return null;
    },
    findNextProgramForChannel: function (currentMatch, index) {
      if (!currentMatch || !index) return null;
      var id = String(currentMatch.channelId || '').toLowerCase().trim();
      var progs = index.exact[id] || index.clean[cleanName(id)] || index.translit[transliterate(cleanName(id))] || [];
      var candidate = null;
      for (var i = 0; i < progs.length; i++) {
        var p = progs[i];
        if (p.startTime >= currentMatch.endTime) {
          if (!candidate || p.startTime < candidate.startTime) candidate = p;
        }
      }
      return candidate;
    },
    findProgramsForChannel: findProgramsForChannel,
    resolveEpgIcon: function (channel, iconsMap) {
      if (!channel || !iconsMap) return null;
      var keys = [];
      if (channel.epgId) keys.push(channel.epgId);
      if (channel.tvgName) keys.push(channel.tvgName);
      if (channel.name) keys.push(channel.name);
      for (var i = 0; i < keys.length; i++) {
        var k = String(keys[i]).toLowerCase().trim();
        if (iconsMap[k]) return iconsMap[k];
        var cl = cleanName(k);
        if (cl && iconsMap[cl]) return iconsMap[cl];
      }
      return null;
    }
  };

  /* ==================== XMLTV Parser ==================== */
  function parseXmlTvDate(str, offsetHours) {
    if (!str) return 0;
    var m = String(str).trim().match(/^(\d{4})(\d{2})(\d{2})(\d{2})(\d{2})(\d{2})?(?:\s*([+-]\d{2})(\d{2}))?/);
    if (!m) return 0;
    var year = parseInt(m[1], 10);
    var month = parseInt(m[2], 10) - 1;
    var day = parseInt(m[3], 10);
    var hour = parseInt(m[4], 10);
    var min = parseInt(m[5], 10);
    var sec = m[6] ? parseInt(m[6], 10) : 0;
    var utc = Date.UTC(year, month, day, hour, min, sec);
    if (m[7]) {
      var tzSign = m[7][0] === '-' ? -1 : 1;
      var tzH = Math.abs(parseInt(m[7], 10));
      var tzM = parseInt(m[8] || '0', 10);
      utc -= tzSign * (tzH * 60 + tzM) * 60 * 1000;
    }
    if (offsetHours) utc += offsetHours * 3600 * 1000;
    return utc;
  }

  function decodeXmlEntities(str) {
    if (!str || str.indexOf('&') === -1) return str || '';
    return str
      .replace(/&amp;/g, '&')
      .replace(/&lt;/g, '<')
      .replace(/&gt;/g, '>')
      .replace(/&quot;/g, '"')
      .replace(/&apos;/g, "'")
      .replace(/&#(\d+);/g, function (_, n) { return String.fromCharCode(parseInt(n, 10)); })
      .replace(/&#x([0-9a-f]+);/gi, function (_, n) { return String.fromCharCode(parseInt(n, 16)); });
  }

  var XmlTvParser = {
    parse: function (xmlText, sourceUrl, offsetHours, pastMs, futureMs) {
      var now = Date.now();
      var minTime = now - (pastMs || 2 * 24 * 3600 * 1000);
      var maxTime = now + (futureMs || 4 * 24 * 3600 * 1000);
      var programs = [];
      var channelNames = Object.create(null);
      var channelIcons = Object.create(null);

      // Fast regex-based streaming parser (avoids full DOM memory explosion on 50MB+ XMLTV on TVs!)
      var chRe = /<channel\s+[^>]*id=["']([^"']+)["'][^>]*>([\s\S]*?)<\/channel>/gi;
      var m;
      while ((m = chRe.exec(xmlText)) !== null) {
        var cid = decodeXmlEntities(m[1]).toLowerCase().trim();
        var body = m[2];
        var dnRe = /<display-name[^>]*>([\s\S]*?)<\/display-name>/gi;
        var dm;
        while ((dm = dnRe.exec(body)) !== null) {
          var dn = decodeXmlEntities(dm[1]).trim();
          if (dn) {
            if (!channelNames[cid]) channelNames[cid] = [];
            channelNames[cid].push(dn);
          }
        }
        var icM = body.match(/<icon\s+[^>]*src=["']([^"']+)["']/i);
        if (icM) {
          var iconUrl = decodeXmlEntities(icM[1]).trim();
          if (iconUrl) {
            channelIcons[cid] = iconUrl;
            var cl = cleanName(cid);
            if (cl && !channelIcons[cl]) channelIcons[cl] = iconUrl;
            if (channelNames[cid]) {
              channelNames[cid].forEach(function (nm) {
                var nkl = nm.toLowerCase().trim();
                if (!channelIcons[nkl]) channelIcons[nkl] = iconUrl;
                var ncl = cleanName(nkl);
                if (ncl && !channelIcons[ncl]) channelIcons[ncl] = iconUrl;
              });
            }
          }
        }
      }

      var progRe = /<programme\s+([^>]+)>([\s\S]*?)<\/programme>/gi;
      var pm;
      var MAX_PROGRAMS = 120000;
      while ((pm = progRe.exec(xmlText)) !== null && programs.length < MAX_PROGRAMS) {
        var attrs = pm[1];
        var pbody = pm[2];
        var startM = attrs.match(/start=["']([^"']+)["']/i);
        var stopM = attrs.match(/stop=["']([^"']+)["']/i);
        var chanM = attrs.match(/channel=["']([^"']+)["']/i);
        if (!startM || !stopM || !chanM) continue;

        var startTime = parseXmlTvDate(startM[1], offsetHours);
        var endTime = parseXmlTvDate(stopM[1], offsetHours);
        if (!startTime || !endTime || endTime <= startTime) continue;
        if (endTime < minTime || startTime > maxTime) continue;

        var titleM = pbody.match(/<title[^>]*>([\s\S]*?)<\/title>/i);
        if (!titleM) continue;
        var title = decodeXmlEntities(titleM[1]).trim();
        if (!title) continue;
        var descM = pbody.match(/<desc[^>]*>([\s\S]*?)<\/desc>/i);
        var catM = pbody.match(/<category[^>]*>([\s\S]*?)<\/category>/i);

        programs.push({
          channelId: decodeXmlEntities(chanM[1]).trim(),
          title: title,
          startTime: startTime,
          endTime: endTime,
          description: descM ? decodeXmlEntities(descM[1]).trim() : '',
          category: catM ? decodeXmlEntities(catM[1]).trim() : '',
          sourceUrl: sourceUrl || ''
        });
      }

      return { programs: programs, channelNames: channelNames, channelIcons: channelIcons };
    },

    decompressIfNeeded: function (arrayBuffer) {
      var bytes = new Uint8Array(arrayBuffer);
      var isGzip = bytes.length >= 2 && bytes[0] === 0x1f && bytes[1] === 0x8b;
      if (!isGzip) {
        return Promise.resolve(new TextDecoder('utf-8').decode(bytes));
      }
      if (typeof global.DecompressionStream === 'function') {
        var ds = new global.DecompressionStream('gzip');
        var stream = new Blob([bytes]).stream().pipeThrough(ds);
        return new Response(stream).text();
      }
      if (global.OpenIPTVGunzip && typeof global.OpenIPTVGunzip.gunzip === 'function') {
        try {
          var unzipped = global.OpenIPTVGunzip.gunzip(bytes);
          return Promise.resolve(new TextDecoder('utf-8').decode(unzipped));
        } catch (err) {
          return Promise.reject(err);
        }
      }
      return Promise.reject(new Error('GZIP (.xml.gz) decompression unavailable. Use uncompressed XML EPG URL.'));
    }
  };

  /* ==================== Catch-up URL Builder (port of CatchupUrlBuilder.kt) ==================== */
  function formatUtcDate(ms) {
    var d = new Date(ms);
    return d.getUTCFullYear() + '-' +
      ('0' + (d.getUTCMonth() + 1)).slice(-2) + '-' +
      ('0' + d.getUTCDate()).slice(-2) + ':' +
      ('0' + d.getUTCHours()).slice(-2) + '-' +
      ('0' + d.getUTCMinutes()).slice(-2);
  }

  function rebuildUrl(liveUrl, newPath) {
    try {
      var u = new URL(liveUrl);
      u.pathname = newPath;
      return u.toString();
    } catch (e) {
      return null;
    }
  }

  function buildFlussonic(liveUrl, startSec, duration) {
    try {
      var u = new URL(liveUrl);
      var path = u.pathname || '';
      if (!path) return null;
      var ext = '.m3u8';
      if (/\.mpd$/i.test(path)) ext = '.mpd';
      else if (/\.ts$/i.test(path) || /\/mpegts$/i.test(path)) ext = '.ts';
      var newPath;
      if (/\/mpegts$/i.test(path)) {
        newPath = path.substring(0, path.lastIndexOf('/')) + '/timeshift_abs-' + startSec + '.ts';
      } else {
        var lastSeg = path.substring(path.lastIndexOf('/') + 1);
        var base = lastSeg.indexOf('.') !== -1 ? path.substring(0, path.lastIndexOf('/')).replace(/\/+$/, '') : path.replace(/\/+$/, '');
        newPath = base + '/archive-' + startSec + '-' + duration + ext;
      }
      return rebuildUrl(liveUrl, newPath);
    } catch (e) {
      return null;
    }
  }

  function buildFlussonicRelative(liveUrl, secondsBack) {
    try {
      var u = new URL(liveUrl);
      var path = u.pathname || '';
      if (!path) return null;
      var ext = '.m3u8';
      if (/\.mpd$/i.test(path)) ext = '.mpd';
      else if (/\.ts$/i.test(path) || /\/mpegts$/i.test(path)) ext = '.ts';
      var lastSeg = path.substring(path.lastIndexOf('/') + 1);
      var base = lastSeg.indexOf('.') !== -1 ? path.substring(0, path.lastIndexOf('/')).replace(/\/+$/, '') : path.replace(/\/+$/, '');
      var newPath = /\/mpegts$/i.test(path)
        ? base + '/timeshift_abs-' + (Math.floor(Date.now() / 1000) - secondsBack) + '.ts'
        : base + '/timeshift_rel-' + secondsBack + ext;
      return rebuildUrl(liveUrl, newPath);
    } catch (e) {
      return null;
    }
  }

  function buildXtreamCatchup(liveUrl, startSec, duration) {
    try {
      var u = new URL(liveUrl);
      var parts = (u.pathname || '').split('/').filter(Boolean);
      var liveIndex = -1;
      for (var i = parts.length - 1; i >= 0; i--) {
        if (parts[i].toLowerCase() === 'live') { liveIndex = i; break; }
      }
      if (liveIndex < 0 || parts.length < liveIndex + 4) return null;
      var user = parts[liveIndex + 1];
      var pass = parts[liveIndex + 2];
      var streamFile = parts[liveIndex + 3];
      var dot = streamFile.lastIndexOf('.');
      var streamId = dot !== -1 ? streamFile.substring(0, dot) : streamFile;
      var ext = dot !== -1 ? streamFile.substring(dot + 1) : 'ts';
      var newPath = '/timeshift/' + encodeURIComponent(user) + '/' + encodeURIComponent(pass) + '/' + duration + '/' + startSec + '/' + encodeURIComponent(streamId) + '.' + ext;
      return rebuildUrl(liveUrl, newPath);
    } catch (e) {
      return null;
    }
  }

  var CatchupUrlBuilder = {
    build: function (liveUrl, sourceTemplate, mode, startTimeMs, endTimeMs) {
      if (!liveUrl || endTimeMs <= startTimeMs || startTimeMs > Date.now()) return null;
      var startSec = Math.floor(startTimeMs / 1000);
      var endSec = Math.floor(endTimeMs / 1000);
      var duration = Math.max(1, Math.floor((endTimeMs - startTimeMs) / 1000));
      var offset = Math.max(0, Math.floor(Date.now() / 1000) - startSec);
      var startDate = formatUtcDate(startTimeMs);
      var endDate = formatUtcDate(endTimeMs);
      var selectedMode = String(mode || 'Auto').trim().toLowerCase();
      var template = sourceTemplate && sourceTemplate.trim() ? sourceTemplate.trim() : null;

      if (template && ['flussonic', 'fs', 'flussonic-hls', 'flussonic-ts', 'xtream', 'xc', 'xstream-1'].indexOf(selectedMode) === -1) {
        var expanded = template
          .replace(/\$\{start\}|\$start\$|\{start\}/gi, startSec)
          .replace(/\$\{end\}|\$end\$|\{end\}/gi, endSec)
          .replace(/\$\{duration\}|\$duration\$|\{duration\}/gi, duration)
          .replace(/\$\{offset\}|\$offset\$/gi, offset)
          .replace(/\$\{utc\}|\$utc\$|\{utc\}/gi, startSec)
          .replace(/\$\{lutc\}|\$lutc\$|\{lutc\}/gi, endSec)
          .replace(/\$\{timestamp\}|\$timestamp\$/gi, startSec)
          .replace(/\{start_date\}/g, startDate)
          .replace(/\{end_date\}/g, endDate);
        if (/^https?:\/\//i.test(expanded)) return expanded;
        if (expanded[0] === '?' || expanded[0] === '&') {
          return liveUrl + (liveUrl.indexOf('?') !== -1 ? '&' : '?') + expanded.replace(/^[?&]+/, '');
        }
        if (expanded[0] === '/') return rebuildUrl(liveUrl, expanded) || expanded;
        return expanded;
      }

      if (selectedMode === 'xtream' || selectedMode === 'xc' || selectedMode === 'xstream-1') {
        return buildXtreamCatchup(liveUrl, startSec, duration);
      }
      if (selectedMode === 'shift' || selectedMode === 'append' || selectedMode === 'default') {
        return liveUrl + (liveUrl.indexOf('?') !== -1 ? '&' : '?') + 'utc=' + startSec + '&lutc=' + endSec;
      }
      return buildFlussonic(liveUrl, startSec, duration);
    },
    buildRelative: function (liveUrl, mode, secondsBack) {
      if (!liveUrl || secondsBack <= 0) return null;
      var selectedMode = String(mode || 'Auto').trim().toLowerCase();
      var now = Math.floor(Date.now() / 1000);
      if (selectedMode === 'xtream' || selectedMode === 'xc' || selectedMode === 'xstream-1') {
        return buildXtreamCatchup(liveUrl, now - secondsBack, secondsBack);
      }
      if (selectedMode === 'append' || selectedMode === 'shift' || selectedMode === 'default') {
        return liveUrl + (liveUrl.indexOf('?') !== -1 ? '&' : '?') + 'utc=' + (now - secondsBack) + '&lutc=' + now;
      }
      return buildFlussonicRelative(liveUrl, secondsBack);
    }
  };

  /* ==================== Category Icon Resolver (port of CategoryIconResolver.kt) ==================== */
  var FLAG_KEYWORDS = [
    [/\b(ru|rus|russia)\b|россия|российск|русск/i, '🇷🇺'],
    [/\b(ua|ukr|ukraine)\b|украин/i, '🇺🇦'],
    [/\b(by|blr|belarus)\b|беларус|белорус/i, '🇧🇾'],
    [/\b(kz|kaz|kazakhstan)\b|казахстан/i, '🇰🇿'],
    [/\b(us|usa)\b|сша|америк|america/i, '🇺🇸'],
    [/\b(uk|gb|england|britain)\b|великобритан|англия/i, '🇬🇧'],
    [/\b(de|ger|germany)\b|герман|немецк/i, '🇩🇪'],
    [/\b(fr|fra|france)\b|франц/i, '🇫🇷'],
    [/\b(tr|tur|turkey)\b|турц|турецк/i, '🇹🇷'],
    [/\b(it|ita|italy)\b|итал/i, '🇮🇹'],
    [/\b(es|esp|spain)\b|испан/i, '🇪🇸'],
    [/\b(pl|pol|poland)\b|польш|польск/i, '🇵🇱'],
    [/\b(am|arm|armenia)\b|армен/i, '🇦🇲'],
    [/\b(ge|geo|georgia)\b|грузи/i, '🇬🇪'],
    [/\b(az|aze|azerbaijan)\b|азербайджан/i, '🇦🇿'],
    [/\b(uz|uzb|uzbekistan)\b|узбекистан/i, '🇺🇿'],
    [/\b(md|mda|moldova)\b|молдов|молдав/i, '🇲🇩'],
    [/\b(il|isr|israel)\b|израил/i, '🇮🇱'],
    [/\b(ca|can|canada)\b|канад/i, '🇨🇦'],
    [/\b(br|bra|brazil)\b|бразил/i, '🇧🇷'],
    [/\b(in|ind|india)\b|инди/i, '🇮🇳'],
    [/\b(cn|chn|china)\b|кита/i, '🇨🇳'],
    [/\b(jp|jpn|japan)\b|япон/i, '🇯🇵'],
    [/\b(kr|kor|korea)\b|коре/i, '🇰🇷']
  ];

  var CategoryIconResolver = {
    resolve: function (title, dynamicEnabled) {
      if (title === 'Favorites') return { type: 'icon', value: 'heart' };
      if (title === 'Recent') return { type: 'icon', value: 'history' };
      if (!dynamicEnabled) return { type: 'icon', value: 'folder' };

      var lower = String(title || '').trim().toLowerCase();
      if (!lower) return { type: 'icon', value: 'folder' };

      for (var i = 0; i < FLAG_KEYWORDS.length; i++) {
        if (FLAG_KEYWORDS[i][0].test(lower)) {
          return { type: 'flag', value: FLAG_KEYWORDS[i][1] };
        }
      }

      if (lower === 'all' || lower === 'все' || lower === 'все каналы') return { type: 'icon', value: 'apps' };
      if (/media station x|^msx$/.test(lower)) return { type: 'icon', value: 'tv' };
      if (/18\+|взрос|adult|xxx|эротик/.test(lower)) return { type: 'icon', value: 'lock' };
      if (/мульт|детск|kids|child|cartoon|аниме|anime/.test(lower)) return { type: 'icon', value: 'kids' };
      if (/кино|фильм|movie|cinema|film|сериал|series/.test(lower)) return { type: 'icon', value: 'movie' };
      if (/наук|science/.test(lower)) return { type: 'icon', value: 'science' };
      if (/путешеств|travel|мир /.test(lower)) return { type: 'icon', value: 'globe' };
      if (/познав|документ|истори|природ|образован|discovery|docu|educat|history|nature/.test(lower)) return { type: 'icon', value: 'edu' };
      if (/новост|news|информ/.test(lower)) return { type: 'icon', value: 'news' };
      if (/спорт|sport|футбол|football|soccer|хоккей|hockey|ufc|mma/.test(lower)) return { type: 'icon', value: 'sport' };
      if (/радио|radio/.test(lower)) return { type: 'icon', value: 'radio' };
      if (/музык|music|клип|mtv/.test(lower)) return { type: 'icon', value: 'music' };
      if (/игр|game|gaming|киберспорт|esport/.test(lower)) return { type: 'icon', value: 'games' };
      if (/кулинар|еда|food|cook/.test(lower)) return { type: 'icon', value: 'food' };
      if (/развлек|юмор|комед|шоу|entertain|comedy/.test(lower)) return { type: 'icon', value: 'fun' };
      return { type: 'icon', value: 'folder' };
    }
  };

  global.M3uParser = M3uParser;
  global.XmlTvParser = XmlTvParser;
  global.EpgMatcher = EpgMatcher;
  global.CatchupUrlBuilder = CatchupUrlBuilder;
  global.CategoryIconResolver = CategoryIconResolver;
})(window);
