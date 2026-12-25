// LockItAll site: download links and mobile navigation.
// Account sign-in and feedback live in account.js.
(function () {
  "use strict";

  // Change githubUser only if you move the release to another GitHub account.
  var CONFIG = {
    githubUser: "kaflesaksham2-spec",
    repo: "lockitall",
    tag: "v1.0",
    apkName: "LockItAll-v1.apk"
  };

  var isPlaceholder = !CONFIG.githubUser || CONFIG.githubUser === "YOUR-GITHUB-USERNAME";
  var base = "https://github.com/" + CONFIG.githubUser + "/" + CONFIG.repo;
  var apkUrl = base + "/releases/download/" + CONFIG.tag + "/" + CONFIG.apkName;
  var releasePage = base + "/releases";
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

  var apkLinks = Array.prototype.slice.call(document.querySelectorAll("a[data-apk]"));
  var apkLabels = Array.prototype.slice.call(document.querySelectorAll("[data-apk-label]"));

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

  // Check that the release asset exists. If it is not published yet, send the
  // buttons to the releases page and say so, instead of leading to a 404.
  if ("fetch" in window && "AbortController" in window) {
    var controller = new AbortController();
    var timer = setTimeout(function () { controller.abort(); }, 6000);
    fetch("https://api.github.com/repos/" + CONFIG.githubUser + "/" + CONFIG.repo + "/releases/tags/" + CONFIG.tag, {
      signal: controller.signal,
      headers: { Accept: "application/vnd.github+json" }
    }).then(function (res) {
      if (res.status !== 404) return; // asset link is the default
      apkLinks.forEach(function (a) {
        a.href = releasePage;
        a.removeAttribute("aria-disabled");
      });
      apkLabels.forEach(function (el) { el.textContent = "View releases on GitHub"; });
      setNote("Version " + CONFIG.tag + " is not published on GitHub yet. The APK will appear on the releases page as soon as it is.");
    }).catch(function () {
      // Offline or rate-limited: keep the direct asset link.
    }).finally(function () {
      clearTimeout(timer);
    });
  }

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
