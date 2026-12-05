// sync trigger
(function () {
  "use strict";
  if (typeof browser === "undefined" || !browser.runtime || !browser.runtime.connectNative) {
    return;
  }

  let port = null;
  let textNodes = [];

  function initPort() {
    try {
      port = browser.runtime.connectNative("cloakweb_translator");
      if (port) {
        port.onMessage.addListener(handleMessage);
        port.onDisconnect.addListener(function () {
          port = null;
        });
      }
    } catch (_) {
      port = null;
    }
  }

  function ensurePort() {
    if (!port) {
      initPort();
    }
    return port;
  }

  function isVisibleText(node) {
    try {
      if (!node || !node.nodeValue) return false;
      const raw = node.nodeValue;
      const trimmed = raw.trim();
      if (trimmed.length <= 1) return false;

      // Must contain at least one letter (Unicode letter or ASCII/Cyrillic alphabet)
      const hasLetter = /[a-zA-Zа-яА-ЯёЁ\u00C0-\u024F\u0400-\u04FF\u4E00-\u9FFF\u3040-\u30FF\uAC00-\uD7AF]/.test(trimmed);
      if (!hasLetter) return false;

      const parent = node.parentElement;
      if (!parent) return false;

      const tag = parent.tagName ? parent.tagName.toUpperCase() : "";
      if (
        tag === "SCRIPT" ||
        tag === "STYLE" ||
        tag === "NOSCRIPT" ||
        tag === "TEXTAREA" ||
        tag === "INPUT" ||
        tag === "SELECT" ||
        tag === "OPTION" ||
        tag === "CODE" ||
        tag === "PRE"
      ) {
        return false;
      }
      if (parent.isContentEditable) return false;

      if (parent.closest && parent.closest('[translate="no"], .notranslate')) {
        return false;
      }

      const style = window.getComputedStyle ? window.getComputedStyle(parent) : null;
      if (style) {
        if (style.display === "none" || style.visibility === "hidden" || style.opacity === "0") {
          return false;
        }
      }

      return true;
    } catch (_) {
      return false;
    }
  }

  function handleMessage(msg) {
    if (!msg || typeof msg !== "object") return;
    const action = msg.action;

    if (action === "extract") {
      textNodes = [];
      const items = [];
      if (!document.body) {
        const p = ensurePort();
        if (p) p.postMessage({ action: "extracted", items: [] });
        return;
      }

      try {
        const walker = document.createTreeWalker(
          document.body,
          NodeFilter.SHOW_TEXT,
          {
            acceptNode: function (node) {
              return isVisibleText(node) ? NodeFilter.FILTER_ACCEPT : NodeFilter.FILTER_REJECT;
            }
          }
        );

        let current;
        let index = 0;
        const maxNodes = 600;
        while ((current = walker.nextNode()) && index < maxNodes) {
          const orig = current.nodeValue;
          textNodes.push({ node: current, orig: orig });
          items.push({ index: index, text: orig.trim() });
          index++;
        }
      } catch (_) {}

      const p = ensurePort();
      if (p) {
        p.postMessage({ action: "extracted", items: items });
      }
    } else if (action === "apply") {
      let applied = 0;
      const translations = msg.translations;
      if (translations && typeof translations === "object") {
        for (let i = 0; i < textNodes.length; i++) {
          const entry = textNodes[i];
          if (!entry || !entry.node || !entry.node.isConnected) continue;

          let translated = null;
          const key = String(i);
          if (Object.prototype.hasOwnProperty.call(translations, key)) {
            translated = translations[key];
          } else if (Object.prototype.hasOwnProperty.call(translations, i)) {
            translated = translations[i];
          }

          if (typeof translated === "string" && translated.length > 0) {
            const orig = entry.orig || "";
            const leadMatch = orig.match(/^\s*/);
            const trailMatch = orig.match(/\s*$/);
            const lead = leadMatch ? leadMatch[0] : "";
            const trail = trailMatch ? trailMatch[0] : "";
            entry.node.nodeValue = lead + translated.trim() + trail;
            applied++;
          }
        }
      }
      const p = ensurePort();
      if (p) {
        p.postMessage({ action: "applied", count: applied });
      }
    } else if (action === "restore") {
      let restored = 0;
      for (let i = 0; i < textNodes.length; i++) {
        const entry = textNodes[i];
        if (entry && entry.node && entry.node.isConnected) {
          entry.node.nodeValue = entry.orig;
          restored++;
        }
      }
      const p = ensurePort();
      if (p) {
        p.postMessage({ action: "restored", count: restored });
      }
    }
  }

  initPort();
})();
