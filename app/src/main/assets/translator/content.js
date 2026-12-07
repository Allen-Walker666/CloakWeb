// sync trigger
(function () {
  "use strict";

  if (typeof browser === "undefined" || !browser.runtime || !browser.runtime.connectNative) {
    return;
  }

  let port = null;
  let isTranslating = false;
  let isShowingOriginal = false;
  let isConnecting = false;
  let nodeIdCounter = 0;
  let currentTargetLang = "ru";
  let pendingLanguageReport = null;

  // WeakSet for currently translated text nodes to avoid re-extracting them
  let translatedNodes = new WeakSet();

  // Registry for original texts, nodes, and translated results
  // Map: id -> { id, type: 'text'|'attr', node/element, attrName, orig, translated, lastAppliedValue }
  const nodeMap = new Map();
  const textNodeIds = new WeakMap();
  const elementAttrIds = new WeakMap();

  const IGNORED_TAGS = new Set([
    "SCRIPT", "STYLE", "NOSCRIPT", "CODE", "PRE", "TEXTAREA", "INPUT"
  ]);

  const TRACKED_ATTRS = ["placeholder", "title", "aria-label"];

  function hasLetters(str) {
    return /[a-zA-Zа-яА-ЯёЁ\u00C0-\u024F\u0400-\u04FF\u4E00-\u9FFF\u3040-\u30FF\uAC00-\uD7AF]/.test(str);
  }

  function isTextNeedingTranslation(str, targetLang) {
    if (!str || typeof str !== "string") return false;
    const trimmed = str.trim();
    if (trimmed.length <= 1) return false;
    if (!hasLetters(trimmed)) return false;

    const target = (targetLang || currentTargetLang || "ru").toLowerCase();
    if (target.startsWith("ru")) {
      // If target is Russian:
      // Collect only nodes containing Latin (at least 2 letters: /[a-zA-Z]{2,}/)
      // or other non-Cyrillic scripts (CJK, Arabic, Hebrew, Greek, Hangul, Kana).
      // Skip already Russian strings (Cyrillic, digits, punctuation).
      const hasLatin = /[a-zA-Z]{2,}/.test(trimmed);
      const hasOtherForeign = /[\u4E00-\u9FFF\u3040-\u30FF\uAC00-\uD7AF\u0600-\u06FF\u0590-\u05FF\u0370-\u03FF]/.test(trimmed);
      return hasLatin || hasOtherForeign;
    } else if (target.startsWith("en")) {
      // If target is English:
      // Collect strings with Cyrillic, CJK, Arabic, or accented Latin (e.g. Czech/French/German).
      const hasForeign = /[а-яА-ЯёЁ\u4E00-\u9FFF\u3040-\u30FF\uAC00-\uD7AF\u0600-\u06FF\u00C0-\u024F]/.test(trimmed);
      return hasForeign;
    }
    // For other target languages, require letters
    return hasLetters(trimmed);
  }

  function isElementVisible(el) {
    if (!el || !el.isConnected) return false;
    try {
      const style = window.getComputedStyle ? window.getComputedStyle(el) : null;
      if (!style) return true;
      if (style.display === "none" || style.visibility === "hidden" || style.opacity === "0") {
        return false;
      }
      return true;
    } catch (_) {
      return true;
    }
  }

  function isTextNodeVisible(node, targetLang) {
    if (!node || !node.nodeValue) return false;
    if (translatedNodes.has(node)) return false;

    const raw = node.nodeValue;
    if (!isTextNeedingTranslation(raw, targetLang)) return false;

    const parent = node.parentElement;
    if (!parent) return false;

    const tag = (parent.tagName || "").toUpperCase();
    if (IGNORED_TAGS.has(tag)) return false;
    if (parent.isContentEditable) return false;
    if (parent.closest && parent.closest('[translate="no"], .notranslate')) return false;

    return isElementVisible(parent);
  }

  function registerTextNode(node) {
    if (!node) return null;
    if (textNodeIds.has(node)) {
      const existingId = textNodeIds.get(node);
      const existing = nodeMap.get(existingId);
      if (existing && !existing.translated && !translatedNodes.has(node)) {
        return { id: existingId, text: existing.orig.trim() };
      }
      return null;
    }
    const id = ++nodeIdCounter;
    textNodeIds.set(node, id);
    const orig = node.nodeValue;
    const entry = {
      id: id,
      type: "text",
      node: node,
      orig: orig,
      translated: null,
      lastAppliedValue: null
    };
    nodeMap.set(id, entry);
    return { id: id, text: orig.trim() };
  }

  function registerAttributes(el, itemsList, targetLang) {
    if (!el || !el.getAttribute || !isElementVisible(el)) return;
    if (el.closest && el.closest('[translate="no"], .notranslate')) return;

    let attrMap = elementAttrIds.get(el);
    if (!attrMap) {
      attrMap = new Map();
      elementAttrIds.set(el, attrMap);
    }

    for (let i = 0; i < TRACKED_ATTRS.length; i++) {
      const attr = TRACKED_ATTRS[i];
      if (attrMap.has(attr)) continue;

      const val = el.getAttribute(attr);
      if (!val) continue;
      const trimmed = val.trim();
      if (!isTextNeedingTranslation(trimmed, targetLang)) continue;

      const id = ++nodeIdCounter;
      attrMap.set(attr, id);
      const entry = {
        id: id,
        type: "attr",
        element: el,
        attrName: attr,
        orig: val,
        translated: null,
        lastAppliedValue: null
      };
      nodeMap.set(id, entry);
      itemsList.push({ id: id, text: trimmed });
    }
  }

  function extractAll(maxNodes, targetLang) {
    const lang = targetLang || currentTargetLang || "ru";
    const items = [];
    if (!document.body) return items;

    try {
      const walker = document.createTreeWalker(
        document.body,
        NodeFilter.SHOW_TEXT,
        {
          acceptNode: function (node) {
            return isTextNodeVisible(node, lang) ? NodeFilter.FILTER_ACCEPT : NodeFilter.FILTER_REJECT;
          }
        }
      );

      let current;
      let count = 0;
      const limit = maxNodes || 1500;
      while ((current = walker.nextNode()) && count < limit) {
        const item = registerTextNode(current);
        if (item) {
          items.push(item);
          count++;
        }
      }
    } catch (_) {}

    try {
      const elements = document.body.querySelectorAll("[placeholder], [title], [aria-label]");
      for (let i = 0; i < elements.length; i++) {
        registerAttributes(elements[i], items, lang);
      }
    } catch (_) {}

    return items;
  }

  let observer = null;
  let debounceTimer = null;
  let pendingAddedRoots = [];

  function startObserver() {
    if (observer) return;
    if (!document.body || typeof MutationObserver === "undefined") return;

    observer = new MutationObserver(function (mutations) {
      if (!isTranslating) return;

      let hasAdditions = false;
      for (let i = 0; i < mutations.length; i++) {
        const mut = mutations[i];
        if (mut.type === "childList") {
          if (mut.addedNodes && mut.addedNodes.length > 0) {
            for (let j = 0; j < mut.addedNodes.length; j++) {
              pendingAddedRoots.push(mut.addedNodes[j]);
            }
            hasAdditions = true;
          }
        } else if (mut.type === "characterData") {
          const target = mut.target;
          if (target && target.nodeType === Node.TEXT_NODE) {
            const id = textNodeIds.get(target);
            if (id !== undefined) {
              const entry = nodeMap.get(id);
              if (entry && entry.type === "text") {
                if (entry.lastAppliedValue && target.nodeValue !== entry.lastAppliedValue) {
                  if (target.nodeValue === entry.orig && entry.translated && !isShowingOriginal) {
                    target.nodeValue = entry.lastAppliedValue;
                  } else if (isTextNeedingTranslation(target.nodeValue, currentTargetLang)) {
                    entry.orig = target.nodeValue;
                    entry.translated = null;
                    entry.lastAppliedValue = null;
                    pendingAddedRoots.push(target);
                    hasAdditions = true;
                  }
                }
              }
            } else if (isTextNodeVisible(target, currentTargetLang)) {
              pendingAddedRoots.push(target);
              hasAdditions = true;
            }
          }
        }
      }

      if (hasAdditions) {
        if (debounceTimer) clearTimeout(debounceTimer);
        debounceTimer = setTimeout(processPendingMutations, 300);
      }
    });

    observer.observe(document.body, { childList: true, subtree: true, characterData: true });
  }

  function stopObserver() {
    if (observer) {
      observer.disconnect();
      observer = null;
    }
    if (debounceTimer) {
      clearTimeout(debounceTimer);
      debounceTimer = null;
    }
    pendingAddedRoots = [];
  }

  function processPendingMutations() {
    if (!isTranslating) {
      pendingAddedRoots = [];
      return;
    }
    const roots = pendingAddedRoots.slice();
    pendingAddedRoots = [];
    if (roots.length === 0) return;

    const newItems = [];
    for (let r = 0; r < roots.length; r++) {
      const root = roots[r];
      if (!root || !root.isConnected) continue;

      if (root.nodeType === Node.TEXT_NODE) {
        if (isTextNodeVisible(root, currentTargetLang)) {
          const item = registerTextNode(root);
          if (item) newItems.push(item);
        }
      } else if (root.nodeType === Node.ELEMENT_NODE) {
        try {
          const walker = document.createTreeWalker(
            root,
            NodeFilter.SHOW_TEXT,
            {
              acceptNode: function (node) {
                return isTextNodeVisible(node, currentTargetLang) ? NodeFilter.FILTER_ACCEPT : NodeFilter.FILTER_REJECT;
              }
            }
          );
          let cur;
          while ((cur = walker.nextNode())) {
            const item = registerTextNode(cur);
            if (item) newItems.push(item);
          }
        } catch (_) {}

        try {
          registerAttributes(root, newItems, currentTargetLang);
          const children = root.querySelectorAll("[placeholder], [title], [aria-label]");
          for (let c = 0; c < children.length; c++) {
            registerAttributes(children[c], newItems, currentTargetLang);
          }
        } catch (_) {}
      }
    }

    if (newItems.length > 0 && port) {
      port.postMessage({ action: "extracted", items: newItems, dynamic: true });
    }
  }

  let recheckTimer = null;
  function scheduleRecheck() {
    if (!isTranslating) return;
    if (recheckTimer) clearTimeout(recheckTimer);
    recheckTimer = setTimeout(function () {
      if (isTranslating) {
        recheckAndEnforceTranslations();
      }
    }, 800);
  }

  function recheckAndEnforceTranslations() {
    if (!isTranslating) return;

    if (!isShowingOriginal) {
      for (const entry of nodeMap.values()) {
        try {
          if (entry.type === "text" && entry.node && entry.node.isConnected && entry.lastAppliedValue) {
            if (entry.node.nodeValue !== entry.lastAppliedValue && entry.node.nodeValue === entry.orig) {
              entry.node.nodeValue = entry.lastAppliedValue;
            }
          }
        } catch (_) {}
      }
    }

    const newItems = [];
    try {
      const walker = document.createTreeWalker(
        document.body,
        NodeFilter.SHOW_TEXT,
        {
          acceptNode: function (node) {
            return isTextNodeVisible(node, currentTargetLang) ? NodeFilter.FILTER_ACCEPT : NodeFilter.FILTER_REJECT;
          }
        }
      );
      let cur;
      while ((cur = walker.nextNode())) {
        if (!textNodeIds.has(cur)) {
          const item = registerTextNode(cur);
          if (item) newItems.push(item);
        }
      }
    } catch (_) {}

    try {
      const elements = document.body.querySelectorAll("[placeholder], [title], [aria-label]");
      for (let i = 0; i < elements.length; i++) {
        registerAttributes(elements[i], newItems, currentTargetLang);
      }
    } catch (_) {}

    if (newItems.length > 0 && port) {
      port.postMessage({ action: "extracted", items: newItems, dynamic: true });
    }
  }

  document.addEventListener("click", scheduleRecheck, true);
  window.addEventListener("load", scheduleRecheck);
  window.addEventListener("popstate", scheduleRecheck);
  window.addEventListener("hashchange", scheduleRecheck);

  function applyTranslations(translations) {
    let count = 0;
    if (!translations || typeof translations !== "object") return 0;

    for (const [key, val] of Object.entries(translations)) {
      const id = parseInt(key, 10);
      const entry = nodeMap.get(id);
      if (!entry) continue;

      const translatedStr = typeof val === "string" ? val.trim() : "";
      if (!translatedStr) continue;

      entry.translated = translatedStr;

      if (entry.type === "text") {
        if (entry.node && entry.node.isConnected) {
          const orig = entry.orig || "";
          const lead = (orig.match(/^\s*/) || [""])[0];
          const trail = (orig.match(/\s*$/) || [""])[0];
          entry.lastAppliedValue = lead + translatedStr + trail;
          entry.node.nodeValue = entry.lastAppliedValue;
          translatedNodes.add(entry.node);
          count++;
        }
      } else if (entry.type === "attr") {
        if (entry.element && entry.element.isConnected) {
          entry.lastAppliedValue = translatedStr;
          entry.element.setAttribute(entry.attrName, translatedStr);
          count++;
        }
      }
    }
    return count;
  }

  function restoreAll() {
    isTranslating = false;
    isShowingOriginal = false;
    stopObserver();
    translatedNodes = new WeakSet();

    let count = 0;
    for (const entry of nodeMap.values()) {
      try {
        entry.lastAppliedValue = null;
        if (entry.type === "text") {
          if (entry.node && entry.node.isConnected) {
            entry.node.nodeValue = entry.orig;
            count++;
          }
        } else if (entry.type === "attr") {
          if (entry.element && entry.element.isConnected) {
            if (entry.orig !== null && entry.orig !== undefined) {
              entry.element.setAttribute(entry.attrName, entry.orig);
            } else {
              entry.element.removeAttribute(entry.attrName);
            }
            count++;
          }
        }
      } catch (_) {}
    }
    return count;
  }

  function showOriginalOnly() {
    isShowingOriginal = true;
    for (const entry of nodeMap.values()) {
      try {
        if (entry.type === "text" && entry.node && entry.node.isConnected) {
          entry.node.nodeValue = entry.orig;
        } else if (entry.type === "attr" && entry.element && entry.element.isConnected) {
          if (entry.orig !== null && entry.orig !== undefined) {
            entry.element.setAttribute(entry.attrName, entry.orig);
          } else {
            entry.element.removeAttribute(entry.attrName);
          }
        }
      } catch (_) {}
    }
  }

  function showTranslatedOnly() {
    isShowingOriginal = false;
    for (const entry of nodeMap.values()) {
      try {
        if (!entry.translated) continue;
        if (entry.type === "text" && entry.node && entry.node.isConnected) {
          if (entry.lastAppliedValue) {
            entry.node.nodeValue = entry.lastAppliedValue;
          } else {
            const orig = entry.orig || "";
            const lead = (orig.match(/^\s*/) || [""])[0];
            const trail = (orig.match(/\s*$/) || [""])[0];
            entry.lastAppliedValue = lead + entry.translated + trail;
            entry.node.nodeValue = entry.lastAppliedValue;
          }
        } else if (entry.type === "attr" && entry.element && entry.element.isConnected) {
          entry.element.setAttribute(entry.attrName, entry.translated);
        }
      } catch (_) {}
    }
  }

  function handleMessage(msg) {
    if (!msg || typeof msg !== "object") return;
    const action = msg.action;

    if (action === "extract") {
      if (msg.targetLang) {
        currentTargetLang = msg.targetLang;
      }
      isTranslating = true;
      isShowingOriginal = false;
      const items = extractAll(null, currentTargetLang);
      startObserver();
      if (port) {
        port.postMessage({ action: "extracted", items: items, dynamic: false });
      }
    } else if (action === "apply") {
      isTranslating = true;
      isShowingOriginal = false;
      startObserver();
      const count = applyTranslations(msg.translations);
      if (port) {
        port.postMessage({ action: "applied", count: count });
      }
    } else if (action === "restore") {
      const count = restoreAll();
      if (port) {
        port.postMessage({ action: "restored", count: count });
      }
    } else if (action === "show_original") {
      showOriginalOnly();
      if (port) {
        port.postMessage({ action: "mode_switched", mode: "original" });
      }
    } else if (action === "show_translated") {
      showTranslatedOnly();
      if (port) {
        port.postMessage({ action: "mode_switched", mode: "translated" });
      }
    }
  }

  let languageDetectTimer = null;

  function extractVisibleSampleText(maxLen) {
    try {
      if (!document.body) return "";
      const walker = document.createTreeWalker(
        document.body,
        NodeFilter.SHOW_TEXT,
        {
          acceptNode: function (node) {
            if (!node || !node.nodeValue) return NodeFilter.FILTER_SKIP;
            const t = node.nodeValue.trim();
            if (t.length <= 1 || !hasLetters(t)) return NodeFilter.FILTER_SKIP;
            const p = node.parentElement;
            if (!p || !isElementVisible(p)) return NodeFilter.FILTER_SKIP;
            const tag = (p.tagName || "").toUpperCase();
            if (IGNORED_TAGS.has(tag)) return NodeFilter.FILTER_SKIP;
            return NodeFilter.FILTER_ACCEPT;
          }
        }
      );
      let sample = "";
      let n;
      while ((n = walker.nextNode())) {
        const text = n.nodeValue ? n.nodeValue.trim() : "";
        if (text.length > 0) {
          sample += (sample ? " " : "") + text;
          if (sample.length >= maxLen) break;
        }
      }
      return sample.slice(0, maxLen);
    } catch (_) {
      try {
        return (document.body && document.body.innerText ? document.body.innerText.trim().slice(0, maxLen) : "");
      } catch (__) {
        return "";
      }
    }
  }

  function detectAndSendLanguage() {
    if (isTranslating) return;
    try {
      if (window !== window.top) return;
    } catch (_) {
      return;
    }

    const htmlLang = (document.documentElement && document.documentElement.lang)
      ? document.documentElement.lang.trim()
      : "";
    const textSample = extractVisibleSampleText(800);

    let reportedLang = htmlLang;
    let reportedSample = textSample;

    // Mixed language support:
    // Even if htmlLang matches targetLang (e.g. "ru"), but document.body contains > 120 foreign characters
    // (e.g. an English paragraph with [a-zA-Z] >= 120), report foreign language so browser suggests translation!
    const target = (currentTargetLang || "ru").toLowerCase();
    if (target.startsWith("ru")) {
      const fullText = (document.body && document.body.innerText) ? document.body.innerText : textSample;
      const latinLetters = (fullText.match(/[a-zA-Z]/g) || []).length;
      if (latinLetters >= 120) {
        reportedLang = "en";
        const latinWords = fullText.split(/\s+/).filter(function (w) { return /[a-zA-Z]{2,}/.test(w); }).slice(0, 80).join(" ");
        if (latinWords.length >= 30) {
          reportedSample = latinWords.slice(0, 400);
        }
      } else {
        const cjkChars = (fullText.match(/[\u4E00-\u9FFF\u3040-\u30FF\uAC00-\uD7AF]/g) || []).length;
        if (cjkChars >= 30) {
          reportedLang = "zh";
        }
      }
    } else if (target.startsWith("en")) {
      const fullText = (document.body && document.body.innerText) ? document.body.innerText : textSample;
      const cyrillicLetters = (fullText.match(/[а-яА-ЯёЁ]/g) || []).length;
      if (cyrillicLetters >= 120) {
        reportedLang = "ru";
        const cyrillicWords = fullText.split(/\s+/).filter(function (w) { return /[а-яА-ЯёЁ]{2,}/.test(w); }).slice(0, 80).join(" ");
        if (cyrillicWords.length >= 30) {
          reportedSample = cyrillicWords.slice(0, 400);
        }
      }
    }

    if (reportedLang || reportedSample) {
      const report = {
        action: "pageLanguageDetected",
        url: window.location.href || "",
        htmlLang: reportedLang,
        sample: reportedSample
      };

      if (port) {
        try {
          port.postMessage(report);
          pendingLanguageReport = null;
        } catch (_) {
          pendingLanguageReport = report;
        }
      } else {
        pendingLanguageReport = report;
      }
    }
  }

  function scheduleLanguageDetection(delayMs) {
    if (languageDetectTimer) {
      clearTimeout(languageDetectTimer);
    }
    languageDetectTimer = setTimeout(function () {
      detectAndSendLanguage();
    }, delayMs != null ? delayMs : 800);
  }

  function connectPort() {
    if (port) return;
    if (typeof browser === "undefined" || !browser.runtime || !browser.runtime.connectNative) {
      return;
    }
    try {
      isConnecting = true;
      port = browser.runtime.connectNative("cloakweb_translator");
      if (port) {
        port.onMessage.addListener(handleMessage);
        port.onDisconnect.addListener(function () {
          port = null;
          isConnecting = false;
          setTimeout(function () {
            if (!port) {
              connectPort();
            }
          }, 800);
        });

        // Flush pending language report as soon as port connects!
        if (pendingLanguageReport) {
          try {
            port.postMessage(pendingLanguageReport);
            pendingLanguageReport = null;
          } catch (_) {}
        }

        scheduleLanguageDetection(500);
      }
    } catch (_) {
      port = null;
    } finally {
      isConnecting = false;
    }
  }

  // Connect port immediately on script run
  connectPort();

  // Listen for native ping trigger to re-connect if needed
  window.addEventListener("cloakweb-translate-ping", function () {
    connectPort();
    detectAndSendLanguage();
  });

  // Trigger language detection on DOMContentLoaded, load, and 800ms after load
  if (document.readyState === "complete") {
    detectAndSendLanguage();
    setTimeout(detectAndSendLanguage, 800);
  } else if (document.readyState === "interactive") {
    detectAndSendLanguage();
    window.addEventListener("load", function () {
      detectAndSendLanguage();
      setTimeout(detectAndSendLanguage, 800);
    });
  } else {
    window.addEventListener("DOMContentLoaded", function () {
      detectAndSendLanguage();
    });
    window.addEventListener("load", function () {
      detectAndSendLanguage();
      setTimeout(detectAndSendLanguage, 800);
    });
  }

  // Hook SPA navigation links with 800ms delay
  try {
    const originalPushState = history.pushState;
    if (originalPushState) {
      history.pushState = function () {
        const res = originalPushState.apply(this, arguments);
        scheduleLanguageDetection(800);
        return res;
      };
    }
    const originalReplaceState = history.replaceState;
    if (originalReplaceState) {
      history.replaceState = function () {
        const res = originalReplaceState.apply(this, arguments);
        scheduleLanguageDetection(800);
        return res;
      };
    }
  } catch (_) {}

  window.addEventListener("popstate", function () {
    scheduleLanguageDetection(800);
  });
  window.addEventListener("hashchange", function () {
    scheduleLanguageDetection(800);
  });
})();
