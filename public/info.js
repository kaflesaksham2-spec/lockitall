// LockItAll info pages: changelog (from latest.json) and read-only worker status.
// No trackers, no accounts, no secrets.
(function () {
  "use strict";

  // Mobile navigation for the small header of info pages.
  var toggle = document.querySelector(".nav-toggle");
  var nav = document.getElementById("site-nav");
  if (toggle && nav) {
    toggle.addEventListener("click", function () {
      var open = nav.classList.toggle("open");
      toggle.setAttribute("aria-expanded", open ? "true" : "false");
    });
    nav.addEventListener("click", function (ev) {
      if (ev.target.closest("a")) {
        nav.classList.remove("open");
        toggle.setAttribute("aria-expanded", "false");
      }
    });
  }

  // ---------- Changelog page ----------
  var list = document.getElementById("changelog-list");
  if (list) {
    var fallback = list.innerHTML;
    if ("fetch" in window) {
      fetch("latest.json", { cache: "no-cache" })
        .then(function (res) {
          if (!res.ok) throw new Error("bad status");
          return res.json();
        })
        .then(function (data) {
          var items = Array.isArray(data.changelog) ? data.changelog : [];
          list.innerHTML = "";
          var head = document.createElement("p");
          head.className = "mono-label amber";
          head.textContent = "Version " + (data.version || "?") + (data.publishedAt ? " · " + data.publishedAt : "");
          list.appendChild(head);
          var ul = document.createElement("ul");
          ul.className = "release-changes";
          items.forEach(function (line) {
            var li = document.createElement("li");
            li.textContent = String(line);
            ul.appendChild(li);
          });
          list.appendChild(ul);
          var meta = document.getElementById("changelog-meta");
          if (meta && data.version) {
            meta.textContent = "This page reads the same latest.json file the app uses to check for updates. Current version: " + data.version + ".";
          }
        })
        .catch(function () {
          list.innerHTML = fallback;
        });
    }
  }

  // ---------- Worker status page (read-only health summary) ----------
  var statusNote = document.getElementById("status-note");
  if (statusNote) {
    var WORKER = "https://lockitall-photo.lockitall.workers.dev/health";
    var setText = function (id, text) {
      var el = document.getElementById(id);
      if (el) el.textContent = text;
    };
    var show = function (data) {
      setText("st-provider", data.lastProvider ? String(data.lastProvider) : "No answer yet");
      setText("st-avg", typeof data.avgLatencyMs === "number" ? data.avgLatencyMs + " ms" : "—");
      setText("st-requests", String(data.requests || 0));
      setText("st-success", String(data.success || 0));
      setText("st-failed", String(data.failed || 0));
      var when = "—";
      if (data.lastSuccessAt) {
        try { when = new Date(data.lastSuccessAt).toLocaleString(); } catch (e) { when = String(data.lastSuccessAt); }
      }
      setText("st-last", when);
      var up = typeof data.uptimeSec === "number" ? Math.floor(data.uptimeSec / 60) + " min" : "—";
      setText("st-uptime", up);
      var note = document.getElementById("status-note");
      if (note) note.hidden = true;
    };
    var fail = function () {
      var note = document.getElementById("status-note");
      if (note) {
        note.textContent = "Could not reach the photo check service. It may be offline or not deployed yet.";
        note.hidden = false;
      }
    };
    if ("fetch" in window) {
      var timer = null;
      var controller = "AbortController" in window ? new AbortController() : null;
      if (controller) {
        timer = window.setTimeout(function () { controller.abort(); }, 6000);
      }
      fetch(WORKER, { cache: "no-store", signal: controller ? controller.signal : undefined })
        .then(function (res) {
          if (!res.ok) throw new Error("bad status");
          return res.json();
        })
        .then(show)
        .catch(fail)
        .finally(function () {
          if (timer !== null) window.clearTimeout(timer);
        });
    } else {
      fail();
    }
  }
})();
