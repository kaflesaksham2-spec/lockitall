// LockItAll site: download links, release details and mobile navigation.
(function () {
  "use strict";

  // Change githubUser only if you move the release to another GitHub account.
  var CONFIG = {
    githubUser: "kaflesaksham2-spec",
    repo: "lockitall",
    tag: "v1.5",
    apkName: "LockItAll-v1.5.apk"
  };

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
