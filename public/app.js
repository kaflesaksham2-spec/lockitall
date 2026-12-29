// LockItAll site: download links, release details and mobile navigation.
(function () {
  "use strict";

  // Change githubUser only if you move the release to another GitHub account.
  var CONFIG = {
    githubUser: "kaflesaksham2-spec",
    repo: "lockitall",
    tag: "v1.7",
    apkName: "LockItAll-v1.7.apk",
    // Supporter tip link. Leave empty until the founder has a real link;
    // the footer entry stays hidden while this is empty. No paid tier, no ads.
    tipUrl: ""
  };

  if (CONFIG.tipUrl) {
    var supportItem = document.getElementById("support-item");
    var supportLink = document.getElementById("support-link");
    if (supportItem && supportLink) {
      supportLink.href = CONFIG.tipUrl;
      supportItem.hidden = false;
    }
  }

  var isPlaceholder = !CONFIG.githubUser;
  var base = "https://github.com/" + CONFIG.githubUser + "/" + CONFIG.repo;
  var apkUrl = base + "/releases/download/" + CONFIG.tag + "/" + CONFIG.apkName;
  var releasePage = base + "/releases";
  var releaseApi = "https://api.github.com/repos/" + CONFIG.githubUser + "/" + CONFIG.repo + "/releases/tags/" + CONFIG.tag;
  var note = document.getElementById("download-note");

  function setNote(text) {
    if (!note) return;
    if (text) {
      note.textContent = text;
      note.hidden = false;
    } else {
      note.hidden = true;
      note.textContent = "";
    }
  }

  function setText(selector, text) {
    var nodes = document.querySelectorAll(selector);
    Array.prototype.forEach.call(nodes, function (node) { node.textContent = text; });
  }

  function formatBytes(bytes) {
    if (!bytes || bytes < 1) return "See release page";
    var mb = bytes / (1024 * 1024);
    return mb.toFixed(1) + " MB (" + Number(bytes).toLocaleString("en-US") + " bytes)";
  }

  function formatDate(iso) {
    if (!iso) return "See release page";
    var date = new Date(iso);
    if (isNaN(date.getTime())) return "See release page";
    return date.toLocaleDateString("en-US", { year: "numeric", month: "short", day: "numeric", timeZone: "UTC" });
  }

  var apkLinks = Array.prototype.slice.call(document.querySelectorAll("a[data-apk]"));
  var apkLabels = Array.prototype.slice.call(document.querySelectorAll("[data-apk-label]"));

  function useReleasePage(message) {
    apkLinks.forEach(function (a) {
      a.href = releasePage;
      a.removeAttribute("aria-disabled");
    });
    apkLabels.forEach(function (el) { el.textContent = "View releases on GitHub"; });
    setNote(message || "The APK is on GitHub Releases. Open the release page to download it.");
  }

  apkLinks.forEach(function (a) {
    a.href = isPlaceholder ? releasePage : apkUrl;
    if (isPlaceholder) a.setAttribute("aria-disabled", "true");
  });

  document.querySelectorAll("a[data-release]").forEach(function (a) {
    a.href = releasePage;
  });

  if (isPlaceholder) {
    setNote("The download link is being set up. The APK will be on GitHub Releases soon.");
    return;
  }

  // Read the live release asset so the page shows the real size, date and SHA-256.
  // If the asset is missing or GitHub is unreachable, keep the direct link or
  // send the buttons to the releases page instead of leading to a 404.
  if ("fetch" in window && "AbortController" in window) {
    var controller = new AbortController();
    var timer = setTimeout(function () { controller.abort(); }, 6000);
    fetch(releaseApi, {
      signal: controller.signal,
      headers: { Accept: "application/vnd.github+json" }
    }).then(function (res) {
      if (res.status === 404) {
        useReleasePage("Version " + CONFIG.tag + " is not published on GitHub yet. The APK will appear on the releases page as soon as it is.");
        return;
      }
      if (!res.ok) return;
      return res.json().then(function (release) {
        var assets = release.assets || [];
        var asset = null;
        for (var i = 0; i < assets.length; i++) {
          if (assets[i].name === CONFIG.apkName) {
            asset = assets[i];
            break;
          }
        }
        if (!asset) {
          useReleasePage("The APK for " + CONFIG.tag + " is not on GitHub yet. Check the releases page.");
          return;
        }
        if (asset.browser_download_url) {
          apkLinks.forEach(function (a) {
            a.href = asset.browser_download_url;
            a.removeAttribute("aria-disabled");
          });
        }
        setText("[data-release-name]", asset.name);
        setText("[data-release-size]", formatBytes(asset.size));
        setText("[data-release-date]", formatDate(asset.updated_at || release.published_at || asset.created_at));
        var digest = (asset.digest || "").replace(/^sha256:/i, "");
        if (digest) {
          setText("[data-release-sha]", digest);
          var vt = document.querySelector("[data-release-vt]");
          if (vt) {
            vt.href = "https://www.virustotal.com/gui/file/" + digest;
            vt.textContent = "Check on VirusTotal";
          }
        }
      });
    }).catch(function () {
      // Offline or rate-limited: keep the direct asset link.
    }).finally(function () {
      clearTimeout(timer);
    });
  }

  // Analytics hooks. Connect these to a cookie-free tool later without
  // changing the page markup. No tracker is loaded by this script.
  window.dispatchEvent(new CustomEvent("lockitall:pageview", {
    detail: { path: window.location.pathname }
  }));
  if (typeof window.plausible === "function") window.plausible("pageview");

  document.addEventListener("click", function (ev) {
    var link = ev.target && ev.target.closest ? ev.target.closest("a[data-apk]") : null;
    if (!link) return;
    window.dispatchEvent(new CustomEvent("lockitall:download", {
      detail: { href: link.href }
    }));
    if (typeof window.plausible === "function") window.plausible("Download APK");
  });

  // Mobile navigation
  var toggle = document.querySelector(".nav-toggle");
  var nav = document.getElementById("site-nav");
  if (toggle && nav) {
    function closeNav() {
      nav.classList.remove("open");
      toggle.setAttribute("aria-expanded", "false");
    }
    toggle.addEventListener("click", function () {
      var open = nav.classList.toggle("open");
      toggle.setAttribute("aria-expanded", open ? "true" : "false");
    });
    nav.addEventListener("click", function (ev) {
      if (ev.target.closest("a")) closeNav();
    });
    document.addEventListener("keydown", function (ev) {
      if (ev.key === "Escape" && nav.classList.contains("open")) {
        closeNav();
        toggle.focus();
      }
    });
    document.addEventListener("click", function (ev) {
      if (!nav.classList.contains("open")) return;
      if (!nav.contains(ev.target) && !toggle.contains(ev.target)) closeNav();
    });
  }
})();

// ---------------------------------------------------------------------------
// Motion: header scroll rail and paced reveals.
// Pacing study: "Cloudera: Your journey to enterprise AI" (29s, 14 beats).
// One idea per beat, a quick 280ms entrance, then a short rest.
// ---------------------------------------------------------------------------
(function () {
  "use strict";

  var reduce = !!(window.matchMedia && window.matchMedia("(prefers-reduced-motion: reduce)").matches);
  var header = document.querySelector(".site-header");

  function setHeaderHeight() {
    if (header) document.documentElement.style.setProperty("--header-h", header.offsetHeight + "px");
  }
  setHeaderHeight();
  window.addEventListener("resize", setHeaderHeight);
  window.addEventListener("load", setHeaderHeight);

  // Thin amber rail in the header: how far the page has run.
  var bar = document.getElementById("scroll-bar");
  if (bar) {
    var barQueued = false;
    var drawBar = function () {
      barQueued = false;
      var max = document.documentElement.scrollHeight - window.innerHeight;
      var top = window.pageYOffset || document.documentElement.scrollTop || 0;
      var p = max > 0 ? Math.min(1, Math.max(0, top / max)) : 0;
      bar.style.transform = "scaleX(" + p.toFixed(4) + ")";
    };
    window.addEventListener("scroll", function () {
      if (!barQueued) { barQueued = true; window.requestAnimationFrame(drawBar); }
    }, { passive: true });
    window.addEventListener("resize", drawBar);
    window.addEventListener("load", drawBar);
    drawBar();
  }

  if (reduce || !("IntersectionObserver" in window)) return;

  // Paced reveals: sibs step in 70ms apart, up to five steps.
  var groups = [
    ".section-head", ".step", ".plate", ".game",
    ".facts li", ".faq details", ".shield-figure"
  ];
  var targets = [];
  groups.forEach(function (sel) {
    Array.prototype.forEach.call(document.querySelectorAll(sel), function (el) {
      if (el.closest && el.closest(".journey")) return;
      var prior = 0;
      var sib = el.previousElementSibling;
      while (sib) {
        if (sib.matches && sib.matches(sel)) prior++;
        sib = sib.previousElementSibling;
      }
      el.classList.add("reveal");
      el.style.setProperty("--d", Math.min(prior, 5) * 70 + "ms");
      targets.push(el);
    });
  });
  if (!targets.length) return;
  try {
    var io = new IntersectionObserver(function (entries) {
      entries.forEach(function (entry) {
        if (entry.isIntersecting) {
          entry.target.classList.add("in");
          io.unobserve(entry.target);
        }
      });
    }, { rootMargin: "0px 0px -8% 0px", threshold: 0.08 });
    targets.forEach(function (el) { io.observe(el); });
  } catch (e) {
    targets.forEach(function (el) { el.classList.add("in"); });
  }
})();

// ---------------------------------------------------------------------------
// Motion: the journey. 14 scroll beats, one character (Loki) on one route,
// two paths (habits, arcade) that meet, one shared destination.
// ---------------------------------------------------------------------------
(function () {
  "use strict";

  var reduce = !!(window.matchMedia && window.matchMedia("(prefers-reduced-motion: reduce)").matches);
  var section = document.getElementById("journey");
  if (!section || reduce) return;
  var route = document.getElementById("journey-route");
  var branchH = document.getElementById("journey-branch-habits");
  var branchA = document.getElementById("journey-branch-arcade");
  var dest = document.getElementById("journey-dest");
  var loki = document.getElementById("journey-loki");
  var card = section.querySelector(".journey-card");
  var pin = section.querySelector(".journey-pin");
  var count = document.getElementById("journey-count");
  var tag = document.getElementById("journey-tag");
  var tickBox = document.getElementById("journey-ticks");
  var beats = Array.prototype.slice.call(section.querySelectorAll(".beat"));
  var N = beats.length;
  if (!route || !pin || !card || !N || !route.getTotalLength) return;

  function clamp(v, lo, hi) { return Math.min(hi, Math.max(lo, v)); }

  var total = 0;
  try { total = route.getTotalLength(); } catch (e) { total = 0; }
  if (!total) return;

  var lenH = branchH && branchH.getTotalLength ? branchH.getTotalLength() : 0;
  var lenA = branchA && branchA.getTotalLength ? branchA.getTotalLength() : 0;
  if (branchH) { branchH.style.strokeDasharray = lenH + " " + lenH; branchH.style.strokeDashoffset = lenH; }
  if (branchA) { branchA.style.strokeDasharray = lenA + " " + lenA; branchA.style.strokeDashoffset = lenA; }
  route.style.strokeDasharray = total + " " + total;
  route.style.strokeDashoffset = total;

  var vb = { x: 0, y: 0, width: 1000, height: 260 };
  try {
    var box = route.viewBox && route.viewBox.baseVal;
    if (box && box.width && box.height) {
      vb = { x: box.x, y: box.y, width: box.width, height: box.height };
    }
  } catch (e) { /* keep the fallback box */ }

  // Bigger hit area on phones: a shorter beat distance.
  function perBeat() {
    return window.innerWidth <= 720 ? 190 : 220;
  }
  function applyHeight() {
    section.style.height = "calc(100vh + " + (perBeat() * N) + "px)";
  }

  // One tick per beat. Click a tick to jump to that beat.
  var ticks = [];
  if (tickBox) {
    beats.forEach(function (b, i) {
      var t = document.createElement("button");
      t.type = "button";
      t.className = "journey-tick";
      var tagName = b.getAttribute("data-tag") || "";
      t.setAttribute("aria-label", "Beat " + (i + 1) + (tagName ? ": " + tagName : ""));
      t.addEventListener("click", function () {
        var scrollable = Math.max(1, section.offsetHeight - pin.offsetHeight);
        var top = section.offsetTop + ((i + 0.5) / N) * scrollable;
        try { window.scrollTo({ top: top, behavior: "smooth" }); }
        catch (e) { window.scrollTo(0, top); }
      });
      tickBox.appendChild(t);
      ticks.push(t);
    });
  }

  section.classList.add("is-live");
  applyHeight();
  beats.forEach(function (b, i) { b.setAttribute("aria-hidden", i === 0 ? "false" : "true"); });

  var active = -1;
  function setActive(i) {
    if (i === active) return;
    if (active >= 0) {
      beats[active].classList.remove("is-active");
      beats[active].setAttribute("aria-hidden", "true");
    }
    active = i;
    var b = beats[i];
    b.classList.add("is-active");
    b.setAttribute("aria-hidden", "false");
    if (count) count.textContent = (i + 1 < 10 ? "0" : "") + (i + 1);
    if (tag) {
      tag.textContent = b.getAttribute("data-tag") || "";
      var tone = b.getAttribute("data-tone");
      tag.className = "tag" + (tone === "green" ? " tag-pay" : tone === "red" ? " tag-risk" : "");
    }
    ticks.forEach(function (t, k) {
      t.classList.toggle("is-past", k < i);
      t.classList.toggle("is-now", k === i);
      if (k === i) t.setAttribute("aria-current", "step");
      else t.removeAttribute("aria-current");
    });
  }

  var queued = false;
  function frame() {
    queued = false;
    var rect = section.getBoundingClientRect();
    var scrollable = Math.max(1, section.offsetHeight - pin.offsetHeight);
    var y = clamp(-rect.top, 0, scrollable);
    var p = y / scrollable;
    var local = p * N; // 0..14, in beats
    setActive(Math.min(N - 1, Math.floor(local)));

    // Amber route draws from the start to the shared destination.
    route.style.strokeDashoffset = total * (1 - p);

    // Paths: habits draws around beat 6, arcade around beat 7, both meet at beat 8.
    if (branchH) branchH.style.strokeDashoffset = lenH * (1 - clamp((local - 5) / 2.6, 0, 1));
    if (branchA) branchA.style.strokeDashoffset = lenA * (1 - clamp((local - 6) / 1.6, 0, 1));
    if (dest) dest.classList.toggle("is-on", local >= 13);

    // Loki rides the route.
    if (loki) {
      var pt = route.getPointAtLength(total * p);
      loki.style.left = ((pt.x - vb.x) / vb.width * 100).toFixed(2) + "%";
      loki.style.top = ((pt.y - vb.y) / vb.height * 100).toFixed(2) + "%";
    }
  }

  window.addEventListener("scroll", function () {
    if (!queued) { queued = true; window.requestAnimationFrame(frame); }
  }, { passive: true });
  window.addEventListener("resize", function () {
    applyHeight();
    queued = false;
    frame();
  });
  window.addEventListener("load", function () {
    applyHeight();
    queued = false;
    frame();
  });
  frame();
})();

// ---------------------------------------------------------------------------
// Hero stage: the loop in six beats, as big 3D type. It replaces the old
// "How scrn points works" panel, so the motion plays at first sight.
// Pacing from the same study: about 2.2s per beat, quick 380ms word flip.
// ---------------------------------------------------------------------------
(function () {
  "use strict";

  var stage = document.getElementById("hero-stage");
  if (!stage) return;
  var word = document.getElementById("hero-word");
  var line = document.getElementById("hero-stage-line");
  var count = document.getElementById("hero-stage-count");
  var loki = document.getElementById("hero-track-loki");
  var live = document.getElementById("hero-track-live");
  var beats = Array.prototype.slice.call(stage.querySelectorAll(".hero-beat"));
  var N = beats.length;
  if (!word || !line || !N) return;

  var reduce = !!(window.matchMedia && window.matchMedia("(prefers-reduced-motion: reduce)").matches);
  var BEAT_MS = 2200;
  var current = -1;
  var timer = null;
  var visible = true;
  var paused = false;

  var total = 0;
  try { total = live && live.getTotalLength ? live.getTotalLength() : 0; } catch (e) { total = 0; }
  if (live && total) live.style.strokeDasharray = total + " " + total;

  function show(i, animate) {
    if (i === current) return;
    current = i;
    var b = beats[i];
    word.textContent = b.getAttribute("data-word") || "";
    line.textContent = b.getAttribute("data-line") || "";
    stage.setAttribute("data-tone", b.getAttribute("data-tone") || "amber");
    if (count) count.textContent = (i + 1 < 10 ? "0" : "") + (i + 1);

    // Loki and the amber line move one step ahead on each beat.
    var q = (i + 1) / N;
    if (live && total) live.style.strokeDashoffset = total * (1 - q);
    if (loki) loki.style.left = (2.1 + q * 95.8).toFixed(2) + "%";

    beats.forEach(function (btn, k) {
      btn.classList.toggle("is-past", k < i);
      btn.classList.toggle("is-now", k === i);
      if (k === i) btn.setAttribute("aria-current", "step");
      else btn.removeAttribute("aria-current");
    });

    if (animate && !reduce) {
      word.classList.remove("is-in");
      line.classList.remove("is-in");
      void word.offsetWidth; // restart the quick flip
      word.classList.add("is-in");
      line.classList.add("is-in");
    }
  }

  function start() {
    if (paused || reduce || timer !== null) return;
    timer = window.setInterval(function () {
      if (!visible) return;
      show((current + 1) % N, true);
    }, BEAT_MS);
  }
  function stop() {
    if (timer !== null) { window.clearInterval(timer); timer = null; }
  }

  beats.forEach(function (btn, k) {
    btn.addEventListener("click", function () {
      show(k, true);
      if (liveRegion) liveRegion.textContent = (word.textContent || "") + ": " + (line.textContent || "");
      if (paused) return;
      stop();
      start();
    });
  });

  // Pause the loop while the stage is off screen or the tab is hidden.
  if ("IntersectionObserver" in window) {
    try {
      new IntersectionObserver(function (entries) {
        entries.forEach(function (e) { visible = e.isIntersecting; });
      }, { threshold: 0.15 }).observe(stage);
    } catch (e) { visible = true; }
  }

  // Pause/play control for the automatic loop (WCAG 2.2.2).
  var pauseBtn = document.getElementById("hero-stage-pause");
  var liveRegion = document.getElementById("hero-stage-live");
  if (pauseBtn && reduce) pauseBtn.hidden = true;
  function setPaused(next) {
    paused = next;
    if (paused) stop(); else start();
    if (pauseBtn) {
      pauseBtn.textContent = paused ? "Play" : "Pause";
      pauseBtn.setAttribute("aria-label", paused ? "Play the automatic loop" : "Pause the automatic loop");
      pauseBtn.classList.toggle("is-paused", paused);
    }
  }
  if (pauseBtn) {
    pauseBtn.addEventListener("click", function () { setPaused(!paused); });
  }

  // Arrow keys move between the six beat buttons when one has focus.
  var beatBar = beats[0] && beats[0].parentNode;
  if (beatBar) {
    beatBar.addEventListener("keydown", function (ev) {
      var idx = beats.indexOf(document.activeElement);
      if (idx < 0) return;
      var next = null;
      if (ev.key === "ArrowRight") next = (idx + 1) % N;
      else if (ev.key === "ArrowLeft") next = (idx + N - 1) % N;
      else if (ev.key === "Home") next = 0;
      else if (ev.key === "End") next = N - 1;
      if (next === null) return;
      ev.preventDefault();
      beats[next].focus();
    });
  }

  show(0, false);
  if (!reduce) {
    // Let the page paint first, then flip the first word in and start the loop.
    window.setTimeout(function () {
      current = -1;
      show(0, true);
      start();
    }, 420);
  }
})();

// ---------------------------------------------------------------------------
// Try it: the loop demo (Lock, Earn, Convert) and the earn-back calculator.
// Example numbers only. The math uses the real app rates.
// ---------------------------------------------------------------------------
(function () {
  "use strict";

  var demo = document.getElementById("loop-demo");
  if (demo) {
    var lockBtn = document.getElementById("demo-lock");
    var earnBtn = document.getElementById("demo-earn");
    var convertBtn = document.getElementById("demo-convert");
    var resetBtn = document.getElementById("demo-reset");
    var statusEl = document.getElementById("demo-status");
    var pointsEl = document.getElementById("demo-points");
    var minutesEl = document.getElementById("demo-minutes");
    var lockedEl = document.getElementById("demo-locked");
    var resultEl = document.getElementById("demo-result");
    var points = 0;
    var minutes = 0;
    var locked = false;

    function render(message, result) {
      if (pointsEl) pointsEl.textContent = String(points);
      if (minutesEl) minutesEl.textContent = minutes + " min";
      if (lockedEl) lockedEl.textContent = locked ? "Locked" : "Open";
      if (lockBtn) lockBtn.disabled = locked;
      if (earnBtn) earnBtn.disabled = !locked;
      if (convertBtn) convertBtn.disabled = !(locked && points >= 10);
      if (message && statusEl) statusEl.textContent = message;
      if (resultEl) resultEl.textContent = result || "";
    }

    if (lockBtn && earnBtn && convertBtn) {
      lockBtn.addEventListener("click", function () {
        locked = true;
        render("Step 2: tap Earn to do a habit and get 10 scrn points.", "");
      });
      earnBtn.addEventListener("click", function () {
        points += 10;
        render("Step 3: tap Convert to turn 10 scrn points into 1 minute.", "+10 scrn points earned.");
      });
      convertBtn.addEventListener("click", function () {
        if (points < 10) return;
        points -= 10;
        minutes += 1;
        render(
          "Loop complete. Earn again for more time, or Reset the demo.",
          "10 scrn points became 1 minute of screen time."
        );
      });
      if (resetBtn) {
        resetBtn.addEventListener("click", function () {
          points = 0;
          minutes = 0;
          locked = false;
          render("Step 1: tap Lock to lock a fake app.", "");
        });
      }
      render("Step 1: tap Lock to lock a fake app.", "");
    }
  }

  var slider = document.getElementById("calc-minutes");
  if (slider) {
    var valueEl = document.getElementById("calc-value");
    var outEl = document.getElementById("calc-out");
    var DAILY_HABIT_POINTS = 150; // 7 one-a-day habits: 20+20+30+20+20+20+20
    function updateCalc() {
      var wanted = Number(slider.value) || 0;
      if (valueEl) valueEl.textContent = String(wanted);
      if (!outEl) return;
      var cost = wanted * 10;
      var cover = Math.min(wanted, DAILY_HABIT_POINTS / 10);
      var shortBy = Math.max(0, wanted - cover);
      var text;
      if (wanted === 0) {
        text = "0 minutes costs 0 scrn points. Move the slider to try a number.";
      } else {
        text = wanted + " minutes a day costs " + cost + " scrn points. " +
          "The 7 one-a-day habits pay up to " + DAILY_HABIT_POINTS + " scrn points = " + (DAILY_HABIT_POINTS / 10) + " minutes.";
        if (shortBy === 0) {
          text += " That covers your day with the one-a-day habits alone.";
        } else {
          text += " You are short " + shortBy + " minute" + (shortBy === 1 ? "" : "s") + ": " +
            shortBy + " push-up" + (shortBy === 1 ? "" : "s") + ", or steps and arcade wins, cover it.";
        }
        text += " The 5-minute unlock bundle costs 45 scrn points instead of 50.";
      }
      outEl.textContent = text;
    }
    slider.addEventListener("input", updateCalc);
    updateCalc();
  }
})();
