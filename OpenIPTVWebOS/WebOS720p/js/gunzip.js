/* OpenIPTV webOS 4.0 - Minimal Pure-ES5 GZIP/DEFLATE Decompressor (RFC 1952 + RFC 1951)
 * Enables .xml.gz EPG decompression on LG webOS 4.0 (Chromium 53) without DecompressionStream.
 */
(function (global) {
  'use strict';

  var LEN_BASE = [3,4,5,6,7,8,9,10,11,13,15,17,19,23,27,31,35,43,51,59,67,83,99,115,131,163,195,227,258];
  var LEN_EXTRA = [0,0,0,0,0,0,0,0,1,1,1,1,2,2,2,2,3,3,3,3,4,4,4,4,5,5,5,5,0];
  var DIST_BASE = [1,2,3,4,5,7,9,13,17,25,33,49,65,97,129,193,257,385,513,769,1025,1537,2049,3073,4097,6145,8193,12289,16385,24577];
  var DIST_EXTRA = [0,0,0,0,1,1,2,2,3,3,4,4,5,5,6,6,7,7,8,8,9,9,10,10,11,11,12,12,13,13];
  var CL_ORDER = [16,17,18,0,8,7,9,6,10,5,11,4,12,3,13,2,14,1,15];

  function buildTable(lengths) {
    var maxBits = 0;
    var i;
    for (i = 0; i < lengths.length; i++) {
      if (lengths[i] > maxBits) maxBits = lengths[i];
    }
    if (maxBits === 0) return { maxBits: 0, table: [] };
    var counts = new Int32Array(maxBits + 1);
    for (i = 0; i < lengths.length; i++) {
      if (lengths[i] > 0) counts[lengths[i]]++;
    }
    var nextCode = new Int32Array(maxBits + 1);
    var code = 0;
    for (i = 1; i <= maxBits; i++) {
      code = (code + counts[i - 1]) << 1;
      nextCode[i] = code;
    }
    var size = 1 << maxBits;
    // Packed entry: (symbol << 5) | bitLen
    var table = new Int32Array(size);
    for (var sym = 0; sym < lengths.length; sym++) {
      var len = lengths[sym];
      if (len === 0) continue;
      var c = nextCode[len]++;
      var rev = 0;
      for (var b = 0; b < len; b++) {
        rev = (rev << 1) | ((c >> b) & 1);
      }
      var step = 1 << len;
      var val = (sym << 5) | len;
      for (var idx = rev; idx < size; idx += step) {
        table[idx] = val;
      }
    }
    return { maxBits: maxBits, mask: size - 1, table: table };
  }

  var FIXED_LIT_LEN = (function () {
    var l = new Uint8Array(288);
    var i;
    for (i = 0; i <= 143; i++) l[i] = 8;
    for (i = 144; i <= 255; i++) l[i] = 9;
    for (i = 256; i <= 279; i++) l[i] = 7;
    for (i = 280; i <= 287; i++) l[i] = 8;
    return buildTable(l);
  })();

  var FIXED_DIST = (function () {
    var l = new Uint8Array(32);
    for (var i = 0; i < 32; i++) l[i] = 5;
    return buildTable(l);
  })();

  function gunzip(inputBytes) {
    var src = inputBytes instanceof Uint8Array ? inputBytes : new Uint8Array(inputBytes);
    var len = src.length;
    if (len < 10 || src[0] !== 0x1f || src[1] !== 0x8b || src[2] !== 8) {
      return src;
    }

    var flg = src[3];
    var pos = 10;
    if (flg & 4) { // FEXTRA
      if (pos + 2 > len) throw new Error('Truncated gzip extra header');
      pos += 2 + (src[pos] | (src[pos + 1] << 8));
    }
    if (flg & 8) { // FNAME
      while (pos < len && src[pos] !== 0) pos++;
      pos++;
    }
    if (flg & 16) { // FCOMMENT
      while (pos < len && src[pos] !== 0) pos++;
      pos++;
    }
    if (flg & 2) pos += 2; // FHCRC

    var outCap = Math.max(65536, len * 4);
    var out = new Uint8Array(outCap);
    var outPos = 0;

    function grow(needed) {
      if (outPos + needed <= out.length) return;
      var nextCap = out.length * 2;
      while (nextCap < outPos + needed) nextCap *= 2;
      var next = new Uint8Array(nextCap);
      next.set(out.subarray(0, outPos));
      out = next;
    }

    var bitBuf = 0;
    var bitCount = 0;

    function needBits(n) {
      while (bitCount < n && pos < len) {
        bitBuf |= src[pos++] << bitCount;
        bitCount += 8;
      }
    }

    function readBits(n) {
      if (n === 0) return 0;
      needBits(n);
      var val = bitBuf & ((1 << n) - 1);
      bitBuf >>>= n;
      bitCount -= n;
      return val;
    }

    function readSymbol(huff) {
      needBits(huff.maxBits);
      var entry = huff.table[bitBuf & huff.mask];
      var bl = entry & 31;
      if (bl === 0) throw new Error('Invalid Huffman code');
      bitBuf >>>= bl;
      bitCount -= bl;
      return entry >>> 5;
    }

    var bfinal = 0;
    while (!bfinal) {
      bfinal = readBits(1);
      var btype = readBits(2);

      if (btype === 0) {
        // Stored uncompressed block
        bitBuf = 0;
        bitCount = 0;
        if (pos + 4 > len) throw new Error('Truncated stored block');
        var blen = src[pos] | (src[pos + 1] << 8);
        pos += 4;
        grow(blen);
        out.set(src.subarray(pos, pos + blen), outPos);
        pos += blen;
        outPos += blen;
      } else {
        var litHuff, distHuff;
        if (btype === 1) {
          litHuff = FIXED_LIT_LEN;
          distHuff = FIXED_DIST;
        } else if (btype === 2) {
          var hlit = readBits(5) + 257;
          var hdist = readBits(5) + 1;
          var hclen = readBits(4) + 4;
          var clLens = new Uint8Array(19);
          for (var c = 0; c < hclen; c++) clLens[CL_ORDER[c]] = readBits(3);
          var clHuff = buildTable(clLens);
          var total = hlit + hdist;
          var lens = new Uint8Array(total);
          var idx = 0;
          while (idx < total) {
            var sym = readSymbol(clHuff);
            if (sym < 16) {
              lens[idx++] = sym;
            } else {
              var rep = 0;
              var val = 0;
              if (sym === 16) {
                rep = readBits(2) + 3;
                val = idx > 0 ? lens[idx - 1] : 0;
              } else if (sym === 17) {
                rep = readBits(3) + 3;
              } else {
                rep = readBits(7) + 11;
              }
              while (rep-- > 0 && idx < total) lens[idx++] = val;
            }
          }
          litHuff = buildTable(lens.subarray(0, hlit));
          distHuff = buildTable(lens.subarray(hlit, total));
        } else {
          throw new Error('Invalid DEFLATE block type: ' + btype);
        }

        while (true) {
          var s = readSymbol(litHuff);
          if (s < 256) {
            grow(1);
            out[outPos++] = s;
          } else if (s === 256) {
            break;
          } else {
            var lIdx = s - 257;
            var matchLen = LEN_BASE[lIdx] + readBits(LEN_EXTRA[lIdx]);
            var dSym = readSymbol(distHuff);
            var dist = DIST_BASE[dSym] + readBits(DIST_EXTRA[dSym]);
            grow(matchLen);
            var copyFrom = outPos - dist;
            for (var k = 0; k < matchLen; k++) {
              out[outPos++] = out[copyFrom + k];
            }
          }
        }
      }
    }

    return out.subarray(0, outPos);
  }

  global.OpenIPTVGunzip = {
    gunzip: gunzip
  };
})(window);
