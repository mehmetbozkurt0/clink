/*
 * clink-game.com — the only script on the site. It does two things and nothing else.
 *
 * 1. The language. English is what loads, whatever the browser is set to: the app made that rule
 *    (docs/superpowers/specs/2026-11-30-english-first-language-design.md) and the site follows it, so
 *    navigator.language is deliberately never read. A choice is remembered per browser.
 * 2. The download button, from ONE value below.
 *
 * With this script blocked the page stays a correct English page: the CSS hides the Turkish elements on its own.
 */

/** Clink's Google Play listing. Empty until the app is published — the button then reads "coming soon" and goes
 *  nowhere. On release day this one line becomes the Play URL and the button turns into the real link. */
var PLAY_URL = "";

/** Where the deletion page sends someone who can no longer open the app. Empty for now, so that paragraph is
 *  not shown at all rather than pointing at a blank. */
var CONTACT_EMAIL = "";

(function () {
  var STORAGE_KEY = "clink-lang";
  var LANGUAGES = ["en", "tr"];

  function stored() {
    try {
      var saved = window.localStorage.getItem(STORAGE_KEY);
      return LANGUAGES.indexOf(saved) >= 0 ? saved : null;
    } catch (e) {
      // Private browsing and blocked storage both throw; English is the answer either way.
      return null;
    }
  }

  function apply(language) {
    document.documentElement.setAttribute("lang", language);
    var buttons = document.querySelectorAll(".langbar button");
    for (var i = 0; i < buttons.length; i++) {
      buttons[i].setAttribute("aria-pressed", String(buttons[i].getAttribute("data-set-lang") === language));
    }
  }

  function choose(language) {
    apply(language);
    try {
      window.localStorage.setItem(STORAGE_KEY, language);
    } catch (e) {
      // The page is still in the chosen language; only remembering it failed.
    }
  }

  function wireLanguage() {
    apply(stored() || "en");
    var buttons = document.querySelectorAll(".langbar button");
    for (var i = 0; i < buttons.length; i++) {
      buttons[i].addEventListener("click", function (event) {
        choose(event.currentTarget.getAttribute("data-set-lang"));
      });
    }
  }

  function wireDownload() {
    var button = document.getElementById("download");
    if (!button || !PLAY_URL) return;
    var link = document.createElement("a");
    link.id = "download";
    link.className = button.className;
    link.setAttribute("data-state", "live");
    link.setAttribute("href", PLAY_URL);
    link.innerHTML = button.innerHTML;
    // The "coming soon" wording lives in the markup; the live button says "Get it on Google Play" instead.
    var labels = link.querySelectorAll("[data-live-label]");
    for (var i = 0; i < labels.length; i++) labels[i].textContent = labels[i].getAttribute("data-live-label");
    button.parentNode.replaceChild(link, button);
  }

  function wireContact() {
    var blocks = document.querySelectorAll("[data-needs-contact]");
    for (var i = 0; i < blocks.length; i++) {
      if (!CONTACT_EMAIL) continue;
      blocks[i].hidden = false;
      var slots = blocks[i].querySelectorAll("[data-contact]");
      for (var j = 0; j < slots.length; j++) {
        slots[j].textContent = CONTACT_EMAIL;
        if (slots[j].tagName === "A") slots[j].setAttribute("href", "mailto:" + CONTACT_EMAIL);
      }
    }
  }

  wireLanguage();
  wireDownload();
  wireContact();
})();
