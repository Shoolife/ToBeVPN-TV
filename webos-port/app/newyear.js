/* The New Year on webOS, as on Android TV (newyear/*.kt), lighter for the TV:
   on by itself from 1 December to 14 January unless turned off in Settings.
   Snow on Home and the splash (CSS animations: the compositor moves them, no
   script per frame), frost on the cards (static pictures under the content),
   the fur hat on the logo, the countdown chip over Home's cards opening Santa's
   workshop (workshop.js, 30 frames a second) and, from 1 to 14 January, the
   year's summary instead. ES5 for Chrome 38. */
(function () {
  'use strict';

  if (!Array.from) {
    Array.from = function (list, map) {
      var n = list.length >>> 0; var out = []; var i;
      for (i = 0; i < n; i += 1) { out.push(map ? map(list[i], i) : list[i]); }
      return out;
    };
  }
  if (window.CanvasRenderingContext2D && !window.CanvasRenderingContext2D.prototype.ellipse) {
    window.CanvasRenderingContext2D.prototype.ellipse = function (x, y, rx, ry, rotation, start, end, ccw) {
      this.save(); this.translate(x, y); this.rotate(rotation); this.scale(rx, ry);
      this.arc(0, 0, 1, start, end, ccw); this.restore();
    };
  }

  var KEY_DECOR = 'nyDecor';
  var KEY_OFFER = 'nyOfferYear';
  var WINDOW_END_DAY_IN_JANUARY = 14;
  var FROST_COUNT = 20;

  function stored(key) { try { return window.localStorage.getItem(key); } catch (ignore) { return null; } }
  function store(key, value) { try { window.localStorage.setItem(key, value); } catch (ignore) {} }
  function two(n) { return n < 10 ? '0' + n : String(n); }

  /* Development only (set by hand in the browser): 'nyPreview' = '1' shows the
     decor any day, 'nyJanuary' = '1' pretends it is January (the summary). */
  function preview() { return stored('nyPreview') === '1'; }
  function january() { return stored('nyJanuary') === '1'; }

  function nowDate() { return new Date(); }
  function inWindow(d) {
    d = d || nowDate();
    if (preview()) { return true; }
    return d.getMonth() === 11 || (d.getMonth() === 0 && d.getDate() <= WINDOW_END_DAY_IN_JANUARY);
  }
  function summaryShown(d) {
    d = d || nowDate();
    return january() || (d.getMonth() === 0 && d.getDate() <= WINDOW_END_DAY_IN_JANUARY);
  }
  function summaryYear(d) {
    d = d || nowDate();
    return d.getMonth() === 0 || january() ? d.getFullYear() - (d.getMonth() === 0 ? 1 : 0) : d.getFullYear();
  }
  function nextNewYear(d) { d = d || nowDate(); return new Date(d.getFullYear() + 1, 0, 1, 0, 0, 0).getTime(); }
  function enabled() { return stored(KEY_DECOR) !== 'off'; }
  function active() { return enabled() && inWindow(); }

  window.TobeNY = function (api) {
    var t = api.t; var plural = api.plural; var esc = api.esc; var emoji = api.emoji; var byId = api.byId;
    var LANG = api.lang;
    var chip = null; var chipTimer = null; var snowHome = null;

    /* ------------------------------------------------------------ snow --- */
    /* Snow.kt: soft flakes at three depths (the near ones bigger, faster and
       brighter), each swaying in the wind on its own. Every flake's place is
       a function of one clock (its fall loops, its sway turns a whole number of
       times per fall), so two renderings show the same snow at the same
       moment: on the splash the flakes are elements moved by CSS (the
       compositor: smooth while the page builds Home under it), on Home a
       canvas drawn 30 times a second (one layer: cheap when screens slide).
       As the splash leaves, one gives way to the other where nothing differs. */
    var SNOW_SCALE = 0.5;
    var SNOW_FRAME_MS = 33;
    var SNOW_W = 1920; var SNOW_H = 1080;
    var SNOW_T0 = Date.now();
    var snowFlakes = null; var snowCanvases = []; var snowLast = 0; var snowRunning = false; var snowSeq = 0;
    var snowImg = null;
    function snowSprite() {
      if (!snowImg) {
        snowImg = new Image();
        snowImg.src = /(^|\s)light(\s|$)/.test(document.body.className) ? 'newyear/flake_light.png' : 'newyear/flake.png';
      }
      return snowImg;
    }
    function makeFlakes(count) {
      var list = []; var i;
      for (i = 0; i < count; i += 1) {
        var p = Math.random(); var depth = p < 0.5 ? 0 : (p < 0.85 ? 1 : 2);
        var r = depth === 0 ? 2.4 + Math.random() * 1.6 : (depth === 1 ? 4 + Math.random() * 2 : 6 + Math.random() * 3.2);
        var speed = depth === 0 ? 28 + Math.random() * 16 : (depth === 1 ? 48 + Math.random() * 20 : 72 + Math.random() * 28);
        var size = r * 3.2; var travel = SNOW_H + size * 2; var dur = travel / speed;
        var freq = 0.15 + Math.random() * 0.25;
        list.push({
          x: Math.random() * SNOW_W, size: size, travel: travel, dur: dur,
          alpha: (depth === 0 ? 90 + Math.random() * 50 : (depth === 1 ? 140 + Math.random() * 50 : 190 + Math.random() * 50)) / 255,
          amp: 12 + Math.random() * 28, cycles: Math.max(1, Math.round(dur * freq)), off: Math.random(),
        });
      }
      return list;
    }
    function flakes(count) { if (!snowFlakes) { snowFlakes = makeFlakes(count); } return snowFlakes; }
    // Where a flake is through its fall at time t (0..1).
    function progress(f, t) { var q = t / f.dur + f.off; return q - Math.floor(q); }
    function snowStill(el) {
      if (document.hidden || document.webkitHidden) { return true; }
      var body = document.body.className; var sp = document.getElementById('splash');
      var spActive = sp && !sp.__gone;
      if (el.__global) {
        // The app's snow, behind everything: drawn already (unseen) once Home is
        // built under the splash, then seen from the splash's fade on, while
        // Home is the screen and lets it show through (snow-through, app.js).
        // (Not before the splash's animation starts: Home is being built then.)
        if (spActive) { return !sp.__started; }
        return !/(^|\s)snow-through(\s|$)/.test(body);
      }
      for (var p = el; p && p !== document.body; p = p.parentNode) {
        var c = typeof p.className === 'string' ? p.className : '';
        if (/(^|\s)(hidden|parked|nav-anim)(\s|$)/.test(c)) { return true; }
      }
      return false;
    }
    var snowRaf = window.requestAnimationFrame || window.webkitRequestAnimationFrame || function (f) { return setTimeout(function () { f(Date.now()); }, 16); };
    function drawSnow(cv, t) {
      var sprite = snowSprite(); var c = cv.__ctx; var k;
      c.clearRect(0, 0, cv.width, cv.height);
      for (k = 0; k < snowFlakes.length; k += 1) {
        var f = snowFlakes[k]; var p = progress(f, t);
        var x = f.x + f.amp * Math.sin(p * f.cycles * 6.2832);
        var y = -2 * f.size + f.travel * p;
        var d = f.size * SNOW_SCALE;
        c.globalAlpha = f.alpha;
        c.drawImage(sprite, (x - f.size / 2) * SNOW_SCALE, y * SNOW_SCALE, d, d);
      }
      c.globalAlpha = 1;
    }
    function snowFrame() {
      snowCanvases = snowCanvases.filter(function (cv) { return document.body.contains(cv); });
      if (!snowCanvases.length) { snowRunning = false; return; }
      snowRaf(snowFrame);
      var now = Date.now();
      if (now - snowLast < SNOW_FRAME_MS) { return; }
      snowLast = now;
      if (!snowSprite().complete) { return; }
      var t = (now - SNOW_T0) / 1000; var i;
      for (i = 0; i < snowCanvases.length; i += 1) { if (!snowStill(snowCanvases[i])) { drawSnow(snowCanvases[i], t); } }
    }
    function addSnow(parent, count) {
      flakes(count);
      var layer = document.createElement('canvas'); layer.className = 'ny-snow';
      layer.width = Math.round(SNOW_W * SNOW_SCALE); layer.height = Math.round(SNOW_H * SNOW_SCALE);
      layer.__ctx = layer.getContext('2d');
      snowCanvases.push(layer);
      parent.insertBefore(layer, parent.firstChild);
      if (!snowRunning) { snowRunning = true; snowRaf(snowFrame); }
      return layer;
    }
    // The same snow as elements the compositor moves (for the splash).
    function addCssSnow(parent, count) {
      var list = flakes(count); var layer = document.createElement('div'); layer.className = 'ny-snow ny-snow-css';
      var css = ''; var html = ''; var i; var k; var id = 'nys' + (snowSeq += 1);
      var t = (Date.now() - SNOW_T0) / 1000;
      for (i = 0; i < list.length; i += 1) {
        var f = list[i]; var steps = f.cycles * 16; var name = id + '_' + i; var frames = '';
        for (k = 0; k <= steps; k += 1) {
          var q = k / steps;
          var tr = 'translate3d(' + (f.x - f.size / 2 + f.amp * Math.sin(q * f.cycles * 6.2832)).toFixed(1) + 'px,' + (-2 * f.size + f.travel * q).toFixed(1) + 'px,0)';
          frames += (q * 100).toFixed(3) + '%{-webkit-transform:' + tr + ';transform:' + tr + '}';
        }
        css += '@-webkit-keyframes ' + name + '{' + frames + '}@keyframes ' + name + '{' + frames + '}';
        var delay = -(progress(f, t) * f.dur);
        var anim = name + ' ' + f.dur.toFixed(3) + 's linear ' + delay.toFixed(3) + 's infinite';
        html += '<i style="width:' + f.size.toFixed(1) + 'px;height:' + f.size.toFixed(1) + 'px;opacity:' + f.alpha.toFixed(2) + ';-webkit-animation:' + anim + ';animation:' + anim + '"></i>';
      }
      var style = document.createElement('style'); style.textContent = css; document.head.appendChild(style);
      layer.innerHTML = html; layer.__style = style;
      parent.insertBefore(layer, parent.firstChild);
      return layer;
    }
    function removeSnow(layer) {
      if (!layer) { return; }
      var i = snowCanvases.indexOf(layer); if (i >= 0) { snowCanvases.splice(i, 1); }
      if (layer.parentNode) { layer.parentNode.removeChild(layer); }
      if (layer.__style && layer.__style.parentNode) { layer.__style.parentNode.removeChild(layer.__style); }
    }

    /* -------------------------------------------------- the snow globe --- */
    /* SnowGlobe.kt: the shield in a glass globe on a red base; the snow in it
       swirls as the splash appears and settles. The glass and the base are
       drawn once; only the flakes in the glass are drawn again, 30 times a second. */
    var GLOBE_SCALE = 575 / 300;
    function reflection(c, x0, y0, x1, y1, width, color) {
      c.strokeStyle = color; c.lineWidth = width; c.lineCap = 'round';
      c.beginPath(); c.arc(150, 140, 104, Math.atan2(y0 - 140, x0 - 150), Math.atan2(y1 - 140, x1 - 150)); c.stroke();
    }
    function moundPath(c) {
      c.moveTo(20, 236); c.quadraticCurveTo(70, 214, 120, 222); c.quadraticCurveTo(150, 228, 180, 220); c.quadraticCurveTo(236, 210, 280, 234);
    }
    function drawGlass(c, light) {
      // The base's opening first: the globe lies over it (SnowGlobe.kt).
      c.fillStyle = '#7d0d1a'; c.beginPath(); c.ellipse(150, 242, 74, 8, 0, 0, Math.PI * 2); c.fill();
      c.globalAlpha = 0.9; c.fillStyle = '#f6f1e8'; c.beginPath(); c.ellipse(150, 241, 70, 6, 0, 0, Math.PI * 2); c.fill();
      c.globalAlpha = 1;
      c.save(); c.beginPath(); c.arc(150, 140, 124, 0, Math.PI * 2); c.clip();
      if (light) {
        var tint = c.createRadialGradient(150, 130, 0, 150, 140, 124);
        tint.addColorStop(0, 'rgba(214, 232, 250, 0.30)'); tint.addColorStop(0.8, 'rgba(176, 210, 244, 0.38)'); tint.addColorStop(1, 'rgba(140, 186, 236, 0.55)');
        c.fillStyle = tint; c.beginPath(); c.arc(150, 140, 124, 0, Math.PI * 2); c.fill();
      }
      var mound = c.createLinearGradient(0, 210, 0, 280);
      mound.addColorStop(0, '#ffffff'); mound.addColorStop(1, light ? '#b9cde6' : '#c9d8ea');
      c.fillStyle = mound; c.beginPath(); moundPath(c); c.lineTo(280, 280); c.lineTo(20, 280); c.closePath(); c.fill();
      if (light) { c.strokeStyle = 'rgba(120, 165, 215, 0.6)'; c.lineWidth = 1.5; c.beginPath(); moundPath(c); c.stroke(); }
      c.restore();
      var gx = 150 - 126 + 0.38 * 252; var gy = 140 - 126 + 0.32 * 252;
      var glass = c.createRadialGradient(gx, gy, 0, gx, gy, 0.75 * 252);
      glass.addColorStop(0, 'rgba(255, 255, 255, 0.10)'); glass.addColorStop(0.6, 'rgba(191, 230, 255, 0.04)');
      glass.addColorStop(0.92, 'rgba(159, 214, 255, 0.16)'); glass.addColorStop(1, 'rgba(216, 240, 255, 0.45)');
      c.fillStyle = glass; c.beginPath(); c.arc(150, 140, 126, 0, Math.PI * 2); c.fill();
      c.strokeStyle = light ? 'rgba(110, 158, 212, 0.75)' : 'rgba(220, 242, 255, 0.55)'; c.lineWidth = 2;
      c.beginPath(); c.arc(150, 140, 126, 0, Math.PI * 2); c.stroke();
      reflection(c, 58, 92, 120, 32, 9, 'rgba(255, 255, 255, 0.65)');
      reflection(c, 50, 122, 54, 106, 7, 'rgba(255, 255, 255, 0.5)');
      reflection(c, 236, 200, 206, 232, 5, 'rgba(255, 255, 255, 0.22)');
      c.fillStyle = 'rgba(255, 255, 255, 0.85)'; c.beginPath(); c.ellipse(96, 62, 9, 5, -40 * Math.PI / 180, 0, Math.PI * 2); c.fill();
      // The base's front wall last: the sphere's bottom goes down behind it.
      c.fillStyle = 'rgba(0, 0, 0, 0.4)'; c.beginPath(); c.ellipse(150, 332, 112, 10, 0, 0, Math.PI * 2); c.fill();
      var base = c.createLinearGradient(0, 242, 0, 338);
      base.addColorStop(0, '#e2434f'); base.addColorStop(0.55, '#b3162a'); base.addColorStop(1, '#6e0b17');
      c.fillStyle = base; c.beginPath(); c.ellipse(150, 242, 74, 8, 0, Math.PI, 0, true); c.lineTo(262, 328); c.quadraticCurveTo(150, 340, 38, 328); c.closePath(); c.fill();
      c.strokeStyle = '#7d0d1a'; c.lineWidth = 2.5; c.beginPath(); c.ellipse(150, 242, 73, 7.6, 0, Math.PI, 0, true); c.stroke();
      c.strokeStyle = 'rgba(255, 255, 255, 0.25)'; c.lineWidth = 1.5; c.beginPath(); c.ellipse(150, 244, 72, 8, 0, 0.9 * Math.PI, 0.1 * Math.PI, true); c.stroke();
      function gold(x0, x1) {
        var g = c.createLinearGradient(x0, 0, x1, 0);
        g.addColorStop(0, '#a8781c'); g.addColorStop(0.35, '#ffe08a'); g.addColorStop(0.6, '#f2c14e'); g.addColorStop(1, '#8a6114');
        return g;
      }
      c.fillStyle = gold(56.6, 243.4); c.beginPath(); c.moveTo(61.9, 274); c.quadraticCurveTo(150, 286, 238.1, 274); c.lineTo(243.4, 286); c.quadraticCurveTo(150, 298, 56.6, 286); c.closePath(); c.fill();
      c.globalAlpha = 0.9; c.fillStyle = gold(38, 262); c.beginPath(); c.moveTo(44.2, 314); c.quadraticCurveTo(150, 326, 255.8, 314); c.lineTo(262, 328); c.quadraticCurveTo(150, 340, 38, 328); c.closePath(); c.fill();
      c.globalAlpha = 1;
    }
    function addGlobe(icon) {
      var light = /(^|\s)light(\s|$)/.test(document.body.className);
      api.addClass(icon, 'ny-globe');
      var glow = icon.querySelector('.splash-glow');
      if (glow) { var wrap = document.createElement('div'); wrap.className = 'ny-glow-wrap'; glow.parentNode.insertBefore(wrap, glow); wrap.appendChild(glow); }
      var k = GLOBE_SCALE;
      var glass = document.createElement('canvas'); glass.className = 'ny-globe-glass';
      glass.width = Math.round(300 * k); glass.height = Math.round(360 * k);
      var g = glass.getContext('2d'); g.scale(k, k); drawGlass(g, light);
      // The snow in the glass, as SnowGlobe.kt shakes it up: two rings of flakes
      // swirling round the middle and slowing down, the whole settling lower.
      // Only the rings' transforms move (no drawing per frame).
      var html = ''; var ring; var i;
      for (ring = 0; ring < 2; ring += 1) {
        html += '<div class="ny-globe-fall"><div class="ny-globe-ring r' + ring + '">';
        for (i = 0; i < 30; i += 1) {
          var a = Math.random() * Math.PI * 2; var d = Math.sqrt(Math.random()) * (ring ? 0.8 : 0.5) * 118 + (ring ? 10 : 0);
          var fr = (0.8 + Math.random() * 1.9) * k; var x = 126 + Math.cos(a) * d; var y = 126 + Math.sin(a) * d;
          html += '<i style="left:' + (x * k - fr).toFixed(1) + 'px;top:' + (y * k - fr).toFixed(1) + 'px;width:' + (fr * 2).toFixed(1) + 'px;height:' + (fr * 2).toFixed(1) + 'px;opacity:' + (0.55 + Math.random() * 0.45).toFixed(2) + '"></i>';
        }
        html += '</div></div>';
      }
      var snow = document.createElement('div'); snow.className = 'ny-globe-snow'; snow.innerHTML = html;
      icon.appendChild(snow); icon.appendChild(glass);
    }

    /* ---------------------------------------------------------- the hat --- */
    function addHat(box) {
      if (!box || box.querySelector('.ny-hat')) { return; }
      var hat = document.createElement('img'); hat.className = 'ny-hat'; hat.src = 'newyear/furhat.webp'; hat.alt = '';
      box.appendChild(hat);
    }

    /* ------------------------------------------------------ the frost --- */
    /* Every card gets one of the patterns by its place, so neighbours differ
       and a card keeps its own pattern while it stays where it is. */
    var FROSTED = '.card, .settings-card, .sub-card, .server-item, .result-card, .history-card, .dev-card, .faq-card, .promo-col, .af-card, .hero-card';
    function frostAll(root) {
      if (!document.body.className.match(/(^|\s)ny(\s|$)/)) { return; }
      var cards = (root || document).querySelectorAll(FROSTED); var i;
      for (i = 0; i < cards.length; i += 1) {
        var card = cards[i];
        if (card.__nyFrost) { continue; }
        var n = 0; var p = card; var s = '';
        while (p && p !== document.body) { s += (p.id || p.className || '') + '|' + indexIn(p); p = p.parentNode; }
        for (var k = 0; k < s.length; k += 1) { n = (n * 31 + s.charCodeAt(k)) % 1000003; }
        card.__nyFrost = true;
        api.addClass(card, 'ny-frost');
        api.addClass(card, 'nyf' + (n % FROST_COUNT));
      }
    }
    function indexIn(el) { var i = 0; while ((el = el.previousElementSibling)) { i += 1; } return i; }
    var frostTimer = null;
    function watchFrost() {
      if (!window.MutationObserver) { setInterval(function () { frostAll(); }, 1500); return; }
      new window.MutationObserver(function () {
        if (frostTimer) { return; }
        frostTimer = setTimeout(function () { frostTimer = null; frostAll(); }, 30);
      }).observe(byId('appRoot'), { childList: true, subtree: true });
    }

    /* ------------------------------------------------------- the chip --- */
    function countdownText() {
      var left = nextNewYear() - nowDate().getTime();
      var days = Math.max(1, Math.ceil(left / 86400000));
      if (left > 0 && left <= 86400000) {
        var s = Math.floor(left / 1000);
        return two(Math.floor(s / 3600)) + ':' + two(Math.floor((s % 3600) / 60)) + ':' + two(s % 60);
      }
      return plural('newyear_days', days);
    }
    function renderChip() {
      if (!chip) { return; }
      var summary = summaryShown();
      var html = summary
        ? emoji('🎁') + '<span>' + esc(t('year_summary_chip_long', summaryYear())) + '</span>'
        : emoji('🎄') + '<span>' + esc(t('newyear_countdown_long', countdownText())) + '</span>';
      if (chip.getAttribute('data-html') !== html) { chip.innerHTML = html; chip.setAttribute('data-html', html); }
    }
    function buildChip() {
      var right = document.querySelector('#homeScreen .home-right'); if (!right) { return; }
      chip = document.createElement('button');
      chip.id = 'nyChip'; chip.className = 'ny-chip focusable';
      chip.onclick = function () { if (summaryShown()) { openSummary(); } else { openWorkshop(); } };
      var row = document.createElement('div'); row.className = 'ny-chip-row'; row.appendChild(chip);
      right.insertBefore(row, right.firstChild);
      renderChip();
      chipTimer = setInterval(renderChip, 1000);
    }

    /* --------------------------------------------------- the workshop --- */
    function workshopDays(days) { return plural('newyear_days', days); }
    function openWorkshop() {
      var el = api.openDialog(
        '<div class="ny-ws"><div class="ny-ws-scene"><canvas></canvas></div>' +
        '<h2 class="ny-ws-title">' + esc(t('santa_workshop_title')) + '</h2>' +
        '<div class="ny-ws-row"><div class="ny-ws-left"><div class="ny-ws-bar"><span class="ny-ws-track"><i></i></span><b></b></div>' +
        '<p>' + esc(t('santa_workshop_text')) + '</p></div>' +
        '<div class="ny-ws-right"><div class="ny-ws-count"><b></b><span></span></div>' +
        '<button class="ny-ws-close focusable">' + esc(t('santa_workshop_close')) + '</button></div></div></div>',
        { soft: true, focus: '.ny-ws-close', onKey: function () { return true; }, onClose: function () { stop(); clearInterval(timer); } }
      );
      addClass(el, 'ny-scrim');
      var canvas = el.querySelector('canvas');
      var stop = window.TobeWorkshop ? window.TobeWorkshop.run(canvas, function () {}) : function () {};
      el.querySelector('.ny-ws-close').onclick = api.closeDialog;
      function tick() {
        var now = nowDate(); var target = nextNewYear(now);
        var left = Math.max(0, Math.floor((target - now.getTime()) / 1000));
        var start = new Date(new Date(target).getFullYear() - 1, 11, 1).getTime();
        var ready = Math.min(99, Math.max(3, Math.round((now.getTime() - start) / (target - start) * 100)));
        el.querySelector('.ny-ws-track i').style.width = ready + '%';
        el.querySelector('.ny-ws-bar b').textContent = ready + '%';
        el.querySelector('.ny-ws-count b').textContent = workshopDays(Math.floor(left / 86400));
        el.querySelector('.ny-ws-count span').textContent = two(Math.floor((left % 86400) / 3600)) + ':' + two(Math.floor((left % 3600) / 60)) + ':' + two(left % 60);
      }
      tick();
      var timer = setInterval(tick, 1000);
      setTimeout(function () { addClass(el.querySelector('.ny-ws'), 'in'); }, 16);
    }
    function addClass(el, c) { api.addClass(el, c); }
    function removeClass(el, c) { api.removeClass(el, c); }
    function toggleClass(el, c, on) { api.toggleClass(el, c, on); }

    /* ------------------------------------------------ the year summary --- */
    var COLORS = {
      INTRO: ['#0A1A3A', '#1B4C8C'], DAYS: ['#04303A', '#0D6670'], TRAFFIC: ['#1E0D46', '#173E9A'],
      PAID: ['#2E0A2A', '#7A1F4A'], FRIENDS: ['#062E24', '#1C7350'], TASKS: ['#2E1C06', '#8A5212'],
      SPEED: ['#0A1E3C', '#0F6E8C'], TITLE: ['#241046', '#7A4A10'], LETTER: ['#14233F', '#3B2F63'], FINAL: ['#26060E', '#9A1C2E']
    };
    function grouped(n, decimals) {
      var s = Number(n).toFixed(decimals || 0); var parts = s.split('.');
      var head = parts[0].replace(/\B(?=(\d{3})+(?!\d))/g, LANG === 'ru' ? ' ' : ',');
      return parts.length > 1 ? head + (LANG === 'ru' ? ',' : '.') + parts[1] : head;
    }
    var MONTHS = {
      ru: ['января', 'февраля', 'марта', 'апреля', 'мая', 'июня', 'июля', 'августа', 'сентября', 'октября', 'ноября', 'декабря'],
      en: ['January', 'February', 'March', 'April', 'May', 'June', 'July', 'August', 'September', 'October', 'November', 'December']
    };
    function parseIso(iso) {
      var m = /^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2}):(\d{2})/.exec(String(iso || ''));
      return m ? new Date(Date.UTC(+m[1], +m[2] - 1, +m[3], +m[4], +m[5], +m[6])) : null;
    }
    function longDate(d, withYear) {
      var names = MONTHS[LANG] || MONTHS.en;
      return LANG === 'ru' ? d.getDate() + ' ' + names[d.getMonth()] + (withYear ? ' ' + d.getFullYear() : '')
        : names[d.getMonth()] + ' ' + d.getDate() + (withYear ? ', ' + d.getFullYear() : '');
    }
    /* The guess's three choices: the real figure and two uneven others, in a fixed order. */
    function quizChoices(value, decimals) {
      var seed = Math.floor(value * 1000) % 2147483647 || 1;
      function rnd() { seed = (seed * 16807) % 2147483647; return (seed - 1) / 2147483646; }
      var step = decimals === 0 ? 1 : 0.1;
      function snap(x) { return Math.round(x / step) * step; }
      function shaped(x) { var v = snap(x); if (Math.round(v / step) % 10 === 0) { v += step * (1 + Math.floor(rnd() * 8)); } return snap(v); }
      function f(a, b) { return a + rnd() * (b - a); }
      var pick = Math.floor(rnd() * 3);
      var factors = pick === 0 ? [f(0.30, 0.42), f(0.55, 0.78)] : (pick === 1 ? [f(0.50, 0.75), f(1.35, 1.8)] : [f(1.3, 1.6), f(1.9, 2.6)]);
      var exact = snap(value); var list = [Math.max(step, shaped(value * factors[0])), Math.max(step, shaped(value * factors[1])), exact];
      var seen = {}; var out = []; var i;
      for (i = 0; i < list.length; i += 1) { var k = list[i].toFixed(1); if (!seen[k]) { seen[k] = 1; out.push(list[i]); } }
      if (out.length < 3) { return []; }
      for (i = out.length - 1; i > 0; i -= 1) { var j = Math.floor(rnd() * (i + 1)); var tmp = out[i]; out[i] = out[j]; out[j] = tmp; }
      return out;
    }
    function slidesOf(stats, local) {
      var year = summaryYear(); var out = [];
      out.push({ colors: COLORS.INTRO, emoji: '🎄', value: year, format: function (v) { return String(Math.round(v)); }, title: t('year_summary_intro_title'), note: t('year_summary_intro_note'), intro: true });
      var whole = function (v) { return grouped(Math.round(v), 0); };
      if (stats.days_since_registration > 0) {
        var since = parseIso(stats.registered_at);
        out.push({ colors: COLORS.DAYS, emoji: '🤝', value: stats.days_since_registration, format: whole, title: plural('year_summary_days', stats.days_since_registration).replace(/^\s*\d[\d\s]*\s*/, ''), note: since ? t('year_summary_since', longDate(since, true)) : null });
      }
      var bytes = Number(stats.traffic_lifetime_bytes) || 0;
      if (bytes > 0) {
        var gb = bytes / 1073741824; var value; var decimals; var unit;
        if (gb >= 100) { value = gb; decimals = 0; unit = 'year_summary_traffic_gb'; } else if (gb >= 1) { value = gb; decimals = 1; unit = 'year_summary_traffic_gb'; } else { value = bytes / 1048576; decimals = 0; unit = 'year_summary_traffic_mb'; }
        var films = Math.floor(gb / 6); var songs = Math.floor(bytes / 8388608);
        var notes = [];
        if (stats.traffic_percentile >= 1 && stats.traffic_percentile <= 50) { notes.push(t('year_summary_traffic_top', stats.traffic_percentile)); }
        if (films >= 1) { notes.push(plural('year_summary_films', films)); } else if (songs >= 1) { notes.push(plural('year_summary_songs', songs)); }
        notes.push(t('year_summary_traffic_note'));
        out.push({ colors: COLORS.TRAFFIC, emoji: '🚀', value: value, format: (function (d) { return function (v) { return grouped(v, d); }; }(decimals)), title: t(unit), note: notes.join('\n'),
          quiz: t(unit === 'year_summary_traffic_mb' ? 'year_summary_quiz_traffic_mb' : 'year_summary_quiz_traffic_gb'), choices: quizChoices(value, decimals), unitWord: t(unit).split(' ')[0] });
      }
      var paid = (stats.purchase_count || 0) + (stats.renewal_count || 0);
      if (paid > 0) { out.push({ colors: COLORS.PAID, emoji: '💳', value: paid, format: whole, title: plural('year_summary_paid', paid).replace(/^\s*\d[\d\s]*\s*/, ''), note: t('year_summary_paid_note') }); }
      if (stats.invited_count > 0) {
        var fn = [];
        if (stats.referral_rank) { fn.push(t('year_summary_rank', stats.referral_rank)); }
        if (stats.referral_bonus_days > 0) { fn.push(plural('year_summary_bonus_days', stats.referral_bonus_days)); }
        out.push({ colors: COLORS.FRIENDS, emoji: '👥', value: stats.invited_count, format: whole, title: plural('year_summary_invited', stats.invited_count).replace(/^\s*\d[\d\s]*\s*/, ''), note: fn.length ? fn.join('\n\n') : null });
      }
      if (stats.applied_promocode_count > 0 || stats.completed_task_count > 0) {
        var lines = [];
        if (stats.applied_promocode_count > 0) { lines.push(plural('year_summary_promocodes', stats.applied_promocode_count)); }
        if (stats.completed_task_count > 0) { lines.push(plural('year_summary_tasks', stats.completed_task_count)); }
        out.push({ colors: COLORS.TASKS, emoji: '🎯', value: null, title: lines.join('\n') });
      }
      if (local.speedTests > 0 && local.bestMbps > 0) {
        var sn = [plural('year_summary_speed_tests', local.speedTests)];
        if (local.bestPingMs >= 0) { sn.push(t('year_summary_best_ping', local.bestPingMs)); }
        out.push({ colors: COLORS.SPEED, emoji: '⚡', value: local.bestMbps, format: function (v) { return grouped(v, 0); }, title: t('year_summary_speed_title'), note: sn.join('\n') });
      }
      var title;
      if (stats.invited_count >= 3) { title = ['🤗', 'friends']; }
      else if (gb >= 500 || (stats.traffic_percentile || 101) <= 10) { title = ['🏃', 'marathon']; }
      else if ((stats.days_since_registration || 0) >= 365) { title = ['🏆', 'veteran']; }
      else if (paid >= 3) { title = ['💎', 'supporter']; }
      else if (local.speedTests >= 10) { title = ['⚡', 'speed']; }
      else { title = ['🛡️', 'keeper']; }
      out.push({ colors: COLORS.TITLE, emoji: title[0], value: null, title: t('year_summary_title_heading', year), note: t('year_summary_title_' + title[1] + '_why'), word: t('year_summary_title_' + title[1]) });
      out.push({ colors: COLORS.LETTER, emoji: '✉️', value: null, title: t('year_summary_letter_title'), note: t('year_summary_letter_text') + '\n\n' + t('year_summary_letter_sign'), letter: true });
      return out;
    }

    function loadSummary(done) {
      var left = 3; var stats = null; var failure = null; var local = { speedTests: 0, bestMbps: 0, bestPingMs: -1, referralUrl: null };
      function finish() { left -= 1; if (!left) { done(failure, stats, local); } }
      api.bot('GET', 'api/user/stats/yearly?year=' + summaryYear(), null, function (error, r) {
        if (!error && r.status < 300 && r.body && r.body.success && r.body.data) { stats = r.body.data; }
        else { failure = !error && (r.status === 403 || r.status === 404) ? 'noAccount' : 'failed'; }
        finish();
      });
      api.request('GET', '/api/speedtest/history', null, function (error, r) {
        var list = (!error && r && r.history) || []; var year = summaryYear(); var i;
        for (i = 0; i < list.length; i += 1) {
          var e = list[i]; if (new Date(e.timestamp).getFullYear() !== year) { continue; }
          local.speedTests += 1;
          if (e.download > local.bestMbps) { local.bestMbps = e.download; }
          if (e.ping >= 0 && (local.bestPingMs < 0 || e.ping < local.bestPingMs)) { local.bestPingMs = e.ping; }
        }
        finish();
      });
      api.bot('GET', 'api/referrals?limit=1&offset=0', null, function (error, r) {
        if (!error && r.status < 300 && r.body && r.body.data && r.body.data.referral_url) { local.referralUrl = String(r.body.data.referral_url).replace(/^\s+|\s+$/g, '') || null; }
        finish();
      });
    }

    function splitEmoji(title) {
      var s = String(title || '').replace(/^\s+|\s+$/g, ''); var space = s.indexOf(' ');
      if (space <= 0) { return null; }
      var head = s.substring(0, space);
      if (/[0-9A-Za-zА-Яа-яЁё]/.test(head)) { return null; }
      return [head, s.substring(space + 1)];
    }

    function openSummary() {
      var music = null; var muted = stored('nySummaryMuted') === '1';
      var el = api.openDialog(
        '<div class="ny-ys"><div class="ny-ys-bg a"></div><div class="ny-ys-bg b"></div><div class="ny-ys-flakes"></div>' +
        '<div class="ny-ys-top"><div class="ny-ys-bars"></div><button class="ny-ys-mute focusable"></button></div>' +
        '<div class="ny-ys-stage"></div><button class="ny-ys-root focusable" aria-hidden="true"></button>' +
        '<div class="ny-ys-hint">' + esc(t('year_summary_tv_hint')) + '</div></div>',
        { focus: '.ny-ys-root', onKey: onKey, onClose: function () { removeSnow(ysSnow); if (music) { music.pause(); music = null; } if (countTimer) { clearInterval(countTimer); } } }
      );
      addClass(el, 'ny-scrim-full');
      var stage = el.querySelector('.ny-ys-stage'); var root = el.querySelector('.ny-ys-root'); var mute = el.querySelector('.ny-ys-mute');
      var ysSnow = addSnow(el.querySelector('.ny-ys-flakes'), 90);
      var bgs = [el.querySelector('.ny-ys-bg.a'), el.querySelector('.ny-ys-bg.b')]; var bgFront = 0;
      var slides = []; var page = 0; var answers = {}; var stats = null; var local = null; var countTimer = null; var gift = 'idle'; var giftShown = false;
      function setBg(colors) {
        var next = bgs[1 - bgFront];
        next.style.background = '-webkit-linear-gradient(top, ' + colors[0] + ', ' + colors[1] + ')';
        next.style.background = 'linear-gradient(to bottom, ' + colors[0] + ', ' + colors[1] + ')';
        addClass(next, 'on'); removeClass(bgs[bgFront], 'on'); bgFront = 1 - bgFront;
      }
      function renderMute() { mute.innerHTML = emoji(muted ? '🔇' : '🔊'); }
      mute.onclick = function () { muted = !muted; store('nySummaryMuted', muted ? '1' : '0'); if (music) { music.muted = muted; } renderMute(); };
      renderMute();
      try {
        music = new window.Audio(); music.src = music.canPlayType && music.canPlayType('audio/ogg; codecs="vorbis"') ? 'newyear/year_summary_music.ogg' : 'newyear/year_summary_music.m4a'; music.loop = true; music.volume = 0.6; music.muted = muted;
        var playing = music.play(); if (playing && playing['catch']) { playing['catch'](function () {}); }
      } catch (ignore) { music = null; }
      setBg(COLORS.INTRO);
      stage.innerHTML = '<div class="ny-ys-slide in"><div class="ny-ys-emoji">' + emoji('🎄') + '</div><div class="ny-ys-figure">' + summaryYear() + '</div></div>';

      function count() { return slides.length + 1; }
      function bars() {
        var out = ''; var i;
        for (i = 0; i < count(); i += 1) { out += '<i class="' + (i <= page ? 'on' : '') + '"></i>'; }
        el.querySelector('.ny-ys-bars').innerHTML = out;
      }
      function go(to) {
        if (!slides.length || to < 0 || to >= count() || to === page) { return; }
        var forward = to > page; page = to; giftShown = false; render(forward);
      }
      function onKey(key) {
        var active = document.activeElement;
        if (active && active.className.indexOf('ny-ys-choice') >= 0) {
          var choices = stage.querySelectorAll('.ny-ys-choice'); var i = Array.prototype.indexOf.call(choices, active);
          if (key === 37) { if (i > 0) { choices[i - 1].focus(); } else { go(page - 1); } return true; }
          if (key === 39) { if (i < choices.length - 1) { choices[i + 1].focus(); } else { go(page + 1); } return true; }
          if (key === 38) { mute.focus(); return true; }
          return true;
        }
        if (active === mute) { if (key === 40) { focusSlide(); } return true; }
        if (active && active.className.indexOf('ny-ys-btn') >= 0) {
          var btns = stage.querySelectorAll('.ny-ys-btn'); var b = Array.prototype.indexOf.call(btns, active);
          if (key === 37) { if (b > 0) { btns[b - 1].focus(); } else if (!giftShown) { go(page - 1); } return true; }
          if (key === 39) { if (b < btns.length - 1) { btns[b + 1].focus(); } return true; }
          if (key === 38) { mute.focus(); return true; }
          return true;
        }
        if (key === 37) { go(page - 1); return true; }
        if (key === 39) { go(page + 1); return true; }
        if (key === 38) { mute.focus(); return true; }
        return true;
      }
      root.onclick = function () { go(page + 1); };
      function focusSlide() {
        var first = stage.querySelector('.ny-ys-choice:not([disabled])') || stage.querySelector('.ny-ys-btn');
        (first || root).focus();
      }
      function figureHtml(text, size) { return '<div class="ny-ys-figure' + (size ? ' ' + size : '') + '">' + esc(text) + '</div>'; }
      function noteHtml(note) { return note ? '<p class="ny-ys-note">' + esc(note).replace(/\n/g, '<br>') + '</p>' : ''; }
      function render(forward) {
        bars();
        if (countTimer) { clearInterval(countTimer); countTimer = null; }
        var old = stage.querySelector('.ny-ys-slide');
        var next = document.createElement('div'); next.className = 'ny-ys-slide ' + (forward ? 'from-right' : 'from-left');
        if (page < slides.length) {
          var s = slides[page]; setBg(s.colors);
          var body = '<div class="ny-ys-emoji' + (s.choices && s.choices.length ? ' small' : '') + '">' + emoji(s.emoji) + '</div>';
          if (s.choices && s.choices.length) {
            var answer = answers[page]; var best = s.choices[0]; var i;
            for (i = 1; i < s.choices.length; i += 1) { if (Math.abs(s.choices[i] - s.value) < Math.abs(best - s.value)) { best = s.choices[i]; } }
            body += '<h2 class="ny-ys-quiz">' + esc(s.quiz) + '</h2><div class="ny-ys-choices">';
            for (i = 0; i < s.choices.length; i += 1) {
              var c = s.choices[i]; var cls = answer == null ? '' : (c === best ? ' right' : (c === answer ? ' wrong' : ' dim'));
              body += '<button class="ny-ys-choice focusable' + cls + '" data-i="' + i + '"' + (answer == null ? '' : ' disabled') + '>' + esc(s.format(c) + ' ' + s.unitWord) + '</button>';
            }
            body += '</div>';
            if (answer != null) {
              body += '<div class="ny-ys-verdict ' + (answer === best ? 'right' : 'wrong') + '">' + emoji(t(answer === best ? 'year_summary_quiz_right' : 'year_summary_quiz_wrong')) + '</div>' +
                figureHtml(s.format(0), 'mid') + '<h3 class="ny-ys-title">' + esc(s.title) + '</h3>' + noteHtml(s.note);
            }
          } else if (s.intro) {
            body += figureHtml(String(s.value)) + '<h3 class="ny-ys-title">' + esc(s.title) + '</h3>' + noteHtml(s.note);
          } else if (s.word) {
            body += '<h3 class="ny-ys-title">' + esc(s.title) + '</h3><div class="ny-ys-word">' + esc(s.word) + '</div>' + noteHtml(s.note);
          } else if (s.letter) {
            body += '<h3 class="ny-ys-title">' + esc(s.title) + '</h3><p class="ny-ys-letter">' + emoji(s.note).replace(/\n/g, '<br>') + '</p>';
          } else if (s.value != null) {
            body += figureHtml(s.format(s.value)) + '<h3 class="ny-ys-title">' + esc(s.title) + '</h3>' + noteHtml(s.note);
          } else {
            body += '<h3 class="ny-ys-title big">' + esc(s.title).replace(/\n/g, '<br>') + '</h3>' + noteHtml(s.note);
          }
          next.innerHTML = body;
        } else {
          setBg(COLORS.FINAL);
          next.innerHTML = giftShown ? giftHtml() : lastHtml();
        }
        stage.appendChild(next);
        if (old) { old.className = 'ny-ys-slide out ' + (forward ? 'to-left' : 'to-right'); setTimeout(function () { if (old.parentNode) { old.parentNode.removeChild(old); } }, 420); }
        setTimeout(function () { next.className = 'ny-ys-slide in'; }, 20);
        bindSlide(next);
        if (page === slides.length) { var qr = next.querySelector('canvas'); if (qr) { api.drawQr(qr, local.referralUrl); } }
        setTimeout(focusSlide, 30);
      }
      function bindSlide(node) {
        var s = page < slides.length ? slides[page] : null;
        var choices = node.querySelectorAll('.ny-ys-choice'); var i;
        for (i = 0; i < choices.length; i += 1) {
          choices[i].onclick = function () {
            if (answers[page] != null) { return; }
            answers[page] = s.choices[Number(this.getAttribute('data-i'))]; render(true); root.focus();
            var fig = stage.querySelector('.ny-ys-slide.in .ny-ys-figure, .ny-ys-slide:last-child .ny-ys-figure'); var started = Date.now();
            countTimer = setInterval(function () {
              var p = Math.min(1, (Date.now() - started) / 1200); var e = 1 - Math.pow(1 - p, 3);
              if (fig) { fig.textContent = s.format(s.value * e); }
              if (p >= 1) { clearInterval(countTimer); countTimer = null; }
            }, 40);
          };
        }
        var done = node.querySelector('.ny-ys-done'); if (done) { done.onclick = function () { giftShown = true; renderGift(); }; }
        var activate = node.querySelector('.ny-ys-activate'); if (activate) { activate.onclick = activateGift; }
        var close = node.querySelector('.ny-ys-close'); if (close) { close.onclick = api.closeDialog; }
      }
      function lastHtml() {
        var qr = local && local.referralUrl
          ? '<div class="ny-ys-qr"><div class="ny-ys-qr-plate"><canvas width="512" height="512"></canvas></div><b>' + emoji(t('year_summary_invite')) + '</b><span>' + esc(t('year_summary_invite_qr')) + '</span></div>' : '';
        return '<div class="ny-ys-last' + (qr ? ' with-qr' : '') + '"><div class="ny-ys-last-copy"><div class="ny-ys-emoji">' + emoji('🥂') + '</div>' +
          '<h3 class="ny-ys-title">' + esc(t('year_summary_thanks', summaryYear())) + '</h3><div class="ny-ys-happy">' + esc(t('year_summary_happy_new_year')) + '</div>' +
          '<button class="ny-ys-btn ny-ys-done focusable">' + esc(t('year_summary_done')) + '</button></div>' + qr + '</div>';
      }
      function reward() { return stats && stats.reward ? stats.reward : null; }
      function giftHtml() {
        var r = reward(); var out = '<div class="ny-ys-gift"><div class="ny-ys-emoji">' + emoji('🎁') + '</div>';
        if (!r || !r.code) {
          return out + '<h3 class="ny-ys-title">' + esc(t('year_summary_gift_title')) + '</h3><p class="ny-ys-note">' + emoji(t('year_summary_gift_soon')) + '</p>' +
            '<div class="ny-ys-btns"><button class="ny-ys-btn ny-ys-close focusable">' + esc(t('year_summary_gift_close')) + '</button></div></div>';
        }
        var split = splitEmoji(r.title);
        var until = parseIso(r.expires_at);
        out = '<div class="ny-ys-gift"><div class="ny-ys-emoji">' + emoji(split ? split[0] : '🎁') + '</div>' +
          '<h3 class="ny-ys-gift-title">' + esc(split ? split[1] : (r.title || t('year_summary_gift_title'))) + '</h3>' +
          (r.description ? '<p class="ny-ys-note">' + esc(r.description) + '</p>' : '') +
          '<div class="ny-ys-code">' + esc(r.code) + '</div>' +
          (until ? '<p class="ny-ys-until">' + esc(t('year_summary_gift_until', longDate(new Date(until.getTime() - 1), false))) + '</p>' : '');
        var claimed = r.claimed || gift === 'done';
        if (gift === 'done') { out += '<div class="ny-ys-verdict right">' + emoji(t('year_summary_gift_done')) + '</div>'; }
        else if (gift === 'invalid') { out += '<div class="ny-ys-verdict wrong">' + esc(t('year_summary_gift_invalid')) + '</div>'; }
        else if (gift === 'failed') { out += '<div class="ny-ys-verdict wrong">' + esc(t('year_summary_gift_failed')) + '</div>'; }
        out += '<div class="ny-ys-btns">';
        if (claimed && gift !== 'done') { out += '<span class="ny-ys-received">' + esc(t('year_summary_gift_received')) + '</span>'; }
        else if (!claimed && gift !== 'invalid') { out += '<button class="ny-ys-btn ny-ys-activate focusable"' + (gift === 'activating' ? ' disabled' : '') + '>' + esc(t('year_summary_gift_activate')) + '</button>'; }
        out += '<button class="ny-ys-btn ny-ys-close secondary focusable">' + esc(t('year_summary_gift_close')) + '</button></div></div>';
        return out;
      }
      function renderGift() {
        var slide = stage.querySelector('.ny-ys-slide:last-child'); if (!slide) { return; }
        slide.innerHTML = giftHtml(); bindSlide(slide); setTimeout(focusSlide, 20);
      }
      function activateGift() {
        var r = reward(); if (!r || !r.code || gift === 'activating' || gift === 'done') { return; }
        gift = 'activating'; renderGift();
        api.bot('POST', 'api/user/promocodes/activate', { code: r.code, request_id: api.uuid() }, function (error, res) {
          if (!error && res.status < 300 && res.body && res.body.success) { r.claimed = true; gift = 'done'; renderGift(); if (api.onGift) { api.onGift(); } return; }
          var invalid = !error && res.status === 400;
          api.bot('GET', 'api/user/stats/yearly?year=' + summaryYear(), null, function (e2, again) {
            var claimed = !e2 && again.body && again.body.data && again.body.data.reward && again.body.data.reward.claimed === true;
            if (claimed) { r.claimed = true; }
            gift = claimed ? 'done' : (invalid ? 'invalid' : 'failed'); renderGift();
          });
        });
      }
      function message(text, retry) {
        stage.innerHTML = '<div class="ny-ys-slide in"><p class="ny-ys-note big">' + esc(text) + '</p>' +
          (retry ? '<div class="ny-ys-btns"><button class="ny-ys-btn focusable">' + esc(t('year_summary_retry')) + '</button></div>' : '') + '</div>';
        var b = stage.querySelector('.ny-ys-btn'); if (b) { b.onclick = start; b.focus(); }
      }
      function start() {
        loadSummary(function (failure, s, l) {
          if (!el.parentNode) { return; }
          if (failure === 'noAccount') { message(t('year_summary_no_account'), false); return; }
          if (failure || !s) { message(t('year_summary_failed'), true); return; }
          stats = s; local = l; slides = slidesOf(stats, local); page = 0; stage.innerHTML = ''; render(true);
        });
      }
      start();
      setTimeout(function () { addClass(el.querySelector('.ny-ys'), 'in'); }, 16);
    }

    /* ---------------------------------------------- the Settings card --- */
    function buildSettings() {
      var dark = byId('sThemeDark'); if (!dark) { return; }
      var column = dark.parentNode.parentNode.parentNode;
      var card = document.createElement('div'); card.className = 'settings-card';
      card.innerHTML = '<h2>' + esc(t('newyear_decor_title')) + '</h2><p class="card-hint">' + esc(t('newyear_decor_hint')) + '</p>' +
        '<div class="chips"><button id="nyOn" class="choice-chip focusable" data-up="sThemeDark" data-down="sPage2" data-left="sDevices sPromo" data-right="nyOff">' + esc(t('newyear_decor_on')) + '</button>' +
        '<button id="nyOff" class="choice-chip focusable" data-up="sThemeLight" data-down="sPage2" data-left="nyOn" data-right="cancel">' + esc(t('newyear_decor_off')) + '</button></div>';
      column.appendChild(card);
      dark.setAttribute('data-down', 'nyOn'); byId('sThemeLight').setAttribute('data-down', 'nyOff');
      byId('sPage2').setAttribute('data-up', 'sCheck timeoutPlus nyOff sThemeLight');
      byId('sPage1').setAttribute('data-up', 'sWhatsNew timeoutMinus nyOn sThemeDark');
      byId('nyOn').onclick = function () { setEnabled(true); };
      byId('nyOff').onclick = function () { setEnabled(false); };
      refreshSettings();
    }
    function refreshSettings() {
      var on = byId('nyOn'); var off = byId('nyOff'); if (!on) { return; }
      toggleClass(on, 'selected', enabled()); toggleClass(off, 'selected', !enabled());
    }
    function setEnabled(on) {
      store(KEY_DECOR, on ? 'on' : 'off');
      apply();
      refreshSettings();
    }

    /* ------------------------------------------------------ on and off --- */
    function apply() {
      var on = active();
      toggleClass(document.body, 'ny', on);
      if (on) {
        // Home's own background as a layer under the snow (see style.css).
        var homeScr = byId('homeScreen');
        if (homeScr && !byId('homeBackdrop')) { var bd = document.createElement('div'); bd.id = 'homeBackdrop'; bd.className = 'home-backdrop'; homeScr.insertBefore(bd, homeScr.firstChild); }
        // One snow canvas: behind the splash's logo while it is up, then moved
        // behind Home's cards (app.js moves it as the splash leaves).
        if (!snowHome) {
          var splashEl = byId('splash');
          // The splash shows a CSS copy of the snow; the app's own (a canvas
          // behind everything) waits unseen to take over as the splash leaves.
          snowHome = addSnow(document.body, 90); snowHome.__global = true; snowHome.className += ' ny-snow-global';
        }
        if (!chip) { buildChip(); }
        addHat(byId('sLogo'));
        frostAll();
      } else {
        removeSnow(snowHome); snowHome = null; var oldBd = byId('homeBackdrop'); if (oldBd) { oldBd.parentNode.removeChild(oldBd); }
        if (chip) { var row = chip.parentNode; if (row && row.parentNode) { row.parentNode.removeChild(row); } chip = null; clearInterval(chipTimer); }
        var hats = document.querySelectorAll('#sLogo .ny-hat'); var i;
        for (i = 0; i < hats.length; i += 1) { hats[i].parentNode.removeChild(hats[i]); }
      }
    }

    function init() {
      if (inWindow()) { buildSettings(); }
      if (active()) {
        var splashIcon = document.querySelector('#splash .splash-icon');
        if (splashIcon) { addGlobe(splashIcon); }
      }
      apply();
      watchFrost();
    }

    /* As on the phone (and Android TV): in December a paid user is asked once a
       season to turn the New Year mood on, when it is not fully on (the decor
       switched off, or the light theme). Accepting: the decor on (the dark
       theme is set by the app). */
    function offerSeason() { return new Date(nextNewYear()).getFullYear(); }
    function offerDue(paid, light) {
      if (!paid || (enabled() && !light)) { return false; }
      if (!preview() && nowDate().getMonth() !== 11) { return false; }
      return stored(KEY_OFFER) !== String(offerSeason());
    }
    function answerOffer(accepted) {
      store(KEY_OFFER, String(offerSeason()));
      if (accepted) { setEnabled(true); }
    }
    function offerTitle() {
      var days = Math.max(1, Math.ceil((nextNewYear() - nowDate().getTime()) / 86400000));
      return '🎄 ' + plural('newyear_offer_title', days);
    }
    return { init: init, active: active, offerDue: offerDue, answerOffer: answerOffer, offerTitle: offerTitle, openSummary: openSummary, openWorkshop: openWorkshop, frost: frostAll, snow: function () { return snowHome; } };
  };
}());
