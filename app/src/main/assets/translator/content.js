// sync trigger
(function () {
  "use strict";

  if (typeof browser === "undefined" || !browser.runtime || !browser.runtime.connectNative) {
    return;
  }

  let port = null;
  let myFrameId = null;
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

  const LETTERS_REGEX = /[a-zA-Zа-яА-ЯёЁ\u00C0-\u024F\u1E00-\u1EFF\u0400-\u04FF\u4E00-\u9FFF\u3040-\u30FF\uAC00-\uD7AF\u0600-\u06FF\u0590-\u05FF\u0370-\u03FF\u0900-\u097F\u0E00-\u0E7F\u10A0-\u10FF\u0530-\u058F]/;
  const LATIN_PAIR_REGEX = /[a-zA-Z]{2,}|[a-zA-Z\u00C0-\u024F\u1E00-\u1EFF]{2,}/;
  const NON_CYRILLIC_SCRIPT_REGEX = /[\u4E00-\u9FFF\u3040-\u30FF\uAC00-\uD7AF\u0600-\u06FF\u0590-\u05FF\u0370-\u03FF\u0900-\u097F\u0E00-\u0E7F\u10A0-\u10FF\u0530-\u058F]/;

  function hasLetters(str) {
    return LETTERS_REGEX.test(str);
  }

  function isTextNeedingTranslation(str, targetLang) {
    if (!str || typeof str !== "string") return false;
    const trimmed = str.trim();
    if (trimmed.length <= 1) return false;
    if (!hasLetters(trimmed)) return false;

    const target = (targetLang || currentTargetLang || "ru").toLowerCase();
    if (target.startsWith("ru")) {
      // For Russian target: collect ALL visible nodes/attributes containing at least
      // 2 consecutive Latin letters (/[a-zA-Z]{2,}/ including accented Latin) or any
      // non-Cyrillic alphabet symbols — even on mixed pages whose UI is already Russian.
      return LATIN_PAIR_REGEX.test(trimmed) || NON_CYRILLIC_SCRIPT_REGEX.test(trimmed);
    } else if (target.startsWith("en")) {
      // For English target: collect strings with Cyrillic, CJK, Arabic, Hebrew, Greek, accented Latin, etc.
      const hasForeign = /[а-яА-ЯёЁ\u0400-\u04FF\u4E00-\u9FFF\u3040-\u30FF\uAC00-\uD7AF\u0600-\u06FF\u0590-\u05FF\u0370-\u03FF\u0900-\u097F\u0E00-\u0E7F\u00C0-\u024F\u1E00-\u1EFF]/.test(trimmed);
      return hasForeign;
    }
    // For other target languages, require letters
    return hasLetters(trimmed);
  }

  function isElementVisible(el) {
    if (!el || !el.isConnected) return false;
    try {
      if (el.hidden) return false;
      if (el.closest && el.closest("[hidden]")) return false;
      const style = window.getComputedStyle ? window.getComputedStyle(el) : null;
      if (style) {
        if (style.display === "none" || style.visibility === "hidden" || style.opacity === "0") {
          return false;
        }
      }
      // Check ancestor chain for hidden dropdown/menu containers (display:none does not inherit in getComputedStyle)
      let ancestor = el.parentElement;
      let depth = 0;
      while (ancestor && ancestor !== document.body && depth < 12) {
        if (ancestor.hidden) return false;
        const aStyle = window.getComputedStyle ? window.getComputedStyle(ancestor) : null;
        if (aStyle && (aStyle.display === "none" || aStyle.visibility === "hidden" || aStyle.opacity === "0")) {
          return false;
        }
        ancestor = ancestor.parentElement;
        depth++;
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
        const currentVal = node.nodeValue || "";
        if (currentVal.trim().length > 0) {
          existing.orig = currentVal;
          return { id: existingId, text: currentVal.trim() };
        }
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
      const val = el.getAttribute(attr);
      if (!val) continue;
      const trimmed = val.trim();
      if (!isTextNeedingTranslation(trimmed, targetLang)) continue;

      if (attrMap.has(attr)) {
        const existingId = attrMap.get(attr);
        const existing = nodeMap.get(existingId);
        if (existing && !existing.translated) {
          existing.orig = val;
          itemsList.push({ id: existingId, text: trimmed });
        }
        continue;
      }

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
    // Never block extraction based on document.documentElement.lang matching targetLang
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
  let pendingAddedRoots = new Set();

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
              pendingAddedRoots.add(mut.addedNodes[j]);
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
                    translatedNodes.delete(target);
                    pendingAddedRoots.add(target);
                    hasAdditions = true;
                  }
                }
              }
            } else if (isTextNodeVisible(target, currentTargetLang)) {
              pendingAddedRoots.add(target);
              hasAdditions = true;
            }
          }
        } else if (mut.type === "attributes") {
          const target = mut.target;
          if (target && target.nodeType === Node.ELEMENT_NODE && isElementVisible(target)) {
            pendingAddedRoots.add(target);
            hasAdditions = true;
          }
        }
      }

      if (hasAdditions) {
        if (debounceTimer) clearTimeout(debounceTimer);
        debounceTimer = setTimeout(processPendingMutations, 200);
      }
    });

    observer.observe(document.body, {
      childList: true,
      subtree: true,
      characterData: true,
      attributes: true,
      attributeFilter: ["style", "class", "hidden", "aria-hidden"]
    });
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
    pendingAddedRoots.clear();
  }

  function processPendingMutations() {
    if (!isTranslating) {
      pendingAddedRoots.clear();
      return;
    }
    const roots = Array.from(pendingAddedRoots);
    pendingAddedRoots.clear();
    if (roots.length === 0) return;

    const newItems = [];
    const seenIds = new Set();

    function pushUnique(item) {
      if (item && !seenIds.has(item.id)) {
        seenIds.add(item.id);
        newItems.push(item);
      }
    }

    for (let r = 0; r < roots.length; r++) {
      const root = roots[r];
      if (!root || !root.isConnected) continue;

      if (root.nodeType === Node.TEXT_NODE) {
        if (isTextNodeVisible(root, currentTargetLang)) {
          pushUnique(registerTextNode(root));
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
            pushUnique(registerTextNode(cur));
          }
        } catch (_) {}

        try {
          const attrItems = [];
          registerAttributes(root, attrItems, currentTargetLang);
          const children = root.querySelectorAll("[placeholder], [title], [aria-label]");
          for (let c = 0; c < children.length; c++) {
            registerAttributes(children[c], attrItems, currentTargetLang);
          }
          for (let a = 0; a < attrItems.length; a++) {
            pushUnique(attrItems[a]);
          }
        } catch (_) {}
      }
    }

    if (newItems.length > 0 && port) {
      try {
        port.postMessage({
          action: "extracted",
          items: newItems,
          dynamic: true,
          frameId: myFrameId
        });
      } catch (_) {}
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
    }, 600);
  }

  function recheckAndEnforceTranslations() {
    if (!isTranslating || !document.body) return;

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
        } else {
          const existingId = textNodeIds.get(cur);
          const existing = nodeMap.get(existingId);
          if (existing && !existing.translated && !translatedNodes.has(cur)) {
            const item = registerTextNode(cur);
            if (item) newItems.push(item);
          }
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
      try {
        port.postMessage({
          action: "extracted",
          items: newItems,
          dynamic: true,
          frameId: myFrameId
        });
      } catch (_) {}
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
        entry.translated = null;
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
    const reqId = msg.requestId || "";

    if (action === "init") {
      if (msg.frameId !== undefined && msg.frameId !== null) {
        myFrameId = msg.frameId;
      }
      if (msg.targetLang && msg.targetLang !== currentTargetLang) {
        currentTargetLang = msg.targetLang;
        if (!isTranslating) {
          scheduleLanguageDetection(250);
        }
      }
      return;
    }

    if (msg.frameId !== undefined && msg.frameId !== null) {
      if (myFrameId === null) {
        myFrameId = msg.frameId;
      } else if (action === "apply" && msg.frameId !== myFrameId) {
        // Strict frame isolation: never apply another frame's batch
        return;
      }
    }

    if (action === "extract") {
      if (msg.targetLang) {
        currentTargetLang = msg.targetLang;
      }
      isTranslating = true;
      isShowingOriginal = false;
      const items = extractAll(null, currentTargetLang);
      startObserver();
      if (port) {
        try {
          port.postMessage({
            action: "extracted",
            items: items,
            dynamic: !!msg.dynamic,
            frameId: myFrameId,
            requestId: reqId
          });
        } catch (_) {}
      }
    } else if (action === "apply") {
      isTranslating = true;
      isShowingOriginal = false;
      startObserver();
      const count = applyTranslations(msg.translations);
      if (port) {
        try {
          port.postMessage({
            action: "applied",
            count: count,
            frameId: myFrameId,
            requestId: reqId
          });
        } catch (_) {}
      }
    } else if (action === "restore") {
      const count = restoreAll();
      if (port) {
        try {
          port.postMessage({
            action: "restored",
            count: count,
            frameId: myFrameId,
            requestId: reqId
          });
        } catch (_) {}
      }
    } else if (action === "show_original") {
      showOriginalOnly();
      if (port) {
        try {
          port.postMessage({
            action: "mode_switched",
            mode: "original",
            frameId: myFrameId
          });
        } catch (_) {}
      }
    } else if (action === "show_translated") {
      showTranslatedOnly();
      if (port) {
        try {
          port.postMessage({
            action: "mode_switched",
            mode: "translated",
            frameId: myFrameId
          });
        } catch (_) {}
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

  function extractVisibleForeignSample(maxLen, targetLang) {
    try {
      if (!document.body) return "";
      const walker = document.createTreeWalker(
        document.body,
        NodeFilter.SHOW_TEXT,
        {
          acceptNode: function (node) {
            if (!node || !node.nodeValue) return NodeFilter.FILTER_SKIP;
            const t = node.nodeValue.trim();
            if (!isTextNeedingTranslation(t, targetLang)) return NodeFilter.FILTER_SKIP;
            const p = node.parentElement;
            if (!p || !isElementVisible(p)) return NodeFilter.FILTER_SKIP;
            const tag = (p.tagName || "").toUpperCase();
            if (IGNORED_TAGS.has(tag)) return NodeFilter.FILTER_SKIP;
            if (p.closest && p.closest('[translate="no"], .notranslate')) return NodeFilter.FILTER_SKIP;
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
      return "";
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

    // Mixed-language page handling (e.g. addons.mozilla.org/ru/... with foreign extension descriptions):
    // Never hardcode "en" as the detected language — instead send a clean foreign text sample
    // with empty htmlLang so native LanguageDetector identifies the real language via Google Translate.
    const target = (currentTargetLang || "ru").toLowerCase();
    const htmlMatchesTarget = htmlLang && htmlLang.toLowerCase().split(/[-_]/)[0] === target.split(/[-_]/)[0];

    if (target.startsWith("ru")) {
      const foreignSample = extractVisibleForeignSample(400, target);
      const latinChars = (foreignSample.match(/[a-zA-Z\u00C0-\u024F\u1E00-\u1EFF]/g) || []).length;
      const nonCyrillicChars = (foreignSample.match(NON_CYRILLIC_SCRIPT_REGEX) || []).length;
      const hasSignificantForeign = latinChars >= 60 || nonCyrillicChars >= 20;

      if (htmlMatchesTarget && hasSignificantForeign) {
        reportedLang = "";
        reportedSample = foreignSample;
      } else if (!htmlLang && hasSignificantForeign) {
        reportedSample = foreignSample;
      }
    } else if (target.startsWith("en")) {
      const foreignSample = extractVisibleForeignSample(400, target);
      const foreignChars = (foreignSample.match(/[а-яА-ЯёЁ\u0400-\u04FF\u4E00-\u9FFF\u3040-\u30FF\uAC00-\uD7AF\u0600-\u06FF\u00C0-\u024F]/g) || []).length;
      if (htmlMatchesTarget && foreignChars >= 60) {
        reportedLang = "";
        reportedSample = foreignSample;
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
          myFrameId = null;
          isConnecting = false;
          setTimeout(function () {
            if (!port) {
              connectPort();
            }
          }, 800);
        });

        // Flush pending language report as soon as port connects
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

  function ensureDownloadPort() {
    if (!port && !isConnecting) {
      connectPort();
    }
    return port;
  }

  document.addEventListener("click", function (e) {
    try {
      const target = e.target;
      if (!target) return;
      const anchor = target.closest ? target.closest("a") : null;
      if (!anchor) return;

      const rawHref = anchor.getAttribute("href") || "";
      const href = anchor.href || rawHref;
      if (!href) return;

      const hasDownloadAttr = anchor.hasAttribute("download");
      const downloadFilename = (anchor.getAttribute("download") || "").trim();
      const lowerHref = href.toLowerCase();
      const isBlob = lowerHref.startsWith("blob:");
      const isData = lowerHref.startsWith("data:");
      const isAttachment = lowerHref.includes("response-content-disposition=attachment") ||
        lowerHref.includes("download=") ||
        /[?&]download($|&|=)/i.test(href);

      if (!hasDownloadAttr && !isBlob && !isData && !isAttachment) return;

      if (isBlob || isData) {
        e.preventDefault();
        e.stopPropagation();
        const fallbackName = downloadFilename || "image.png";
        if (isData) {
          const p = ensureDownloadPort();
          if (p) {
            p.postMessage({
              action: "downloadDataUrl",
              dataUrl: href,
              filename: fallbackName
            });
          }
        } else {
          fetch(href)
            .then(function (r) { return r.blob(); })
            .then(function (blob) {
              const reader = new FileReader();
              reader.onloadend = function () {
                const p = ensureDownloadPort();
                if (p && reader.result) {
                  p.postMessage({
                    action: "downloadDataUrl",
                    dataUrl: reader.result,
                    filename: fallbackName
                  });
                }
              };
              reader.readAsDataURL(blob);
            })
            .catch(function () {});
        }
        return;
      }

      if ((hasDownloadAttr || isAttachment) && (lowerHref.startsWith("http://") || lowerHref.startsWith("https://"))) {
        e.preventDefault();
        e.stopPropagation();
        const p = ensureDownloadPort();
        if (p) {
          p.postMessage({
            action: "downloadUrl",
            url: href,
            filename: downloadFilename
          });
        }
      }
    } catch (_) {}
  }, true);

  // Scroll-aware Pull-to-Refresh gesture detection (top-level document only)
  if (window === window.top) {
    let ptrStartX = 0;
    let ptrStartY = 0;
    let ptrCanPull = false;
    let ptrLastSentProgress = 0;
    let ptrActive = false;

    function sendPullProgress(value) {
      const p = ensureDownloadPort();
      if (!p) return;
      try {
        p.postMessage({
          action: "pullProgress",
          progress: value
        });
      } catch (_) {}
    }

    function cancelPull() {
      ptrCanPull = false;
      if (ptrActive || ptrLastSentProgress > 0) {
        ptrActive = false;
        ptrLastSentProgress = 0;
        sendPullProgress(0);
      }
    }

    function isAnyScrollContainerScrolled(target) {
      if ((window.scrollY || 0) > 0) return true;
      if (document.scrollingElement && document.scrollingElement.scrollTop > 0) return true;
      if (document.documentElement && document.documentElement.scrollTop > 0) return true;
      if (document.body && document.body.scrollTop > 0) return true;

      let el = target;
      while (el && el !== document) {
        if (typeof el.scrollTop === "number" && el.scrollTop > 0) {
          return true;
        }
        if (el === document.documentElement) break;
        el = el.parentElement;
      }
      return false;
    }

    window.addEventListener("scroll", function () {
      cancelPull();
    }, true);

    window.addEventListener("touchstart", function (e) {
      try {
        if (!e.touches || e.touches.length !== 1) {
          cancelPull();
          return;
        }
        const touch = e.touches[0];
        ptrStartX = touch.clientX;
        ptrStartY = touch.clientY;
        ptrActive = false;
        ptrLastSentProgress = 0;
        ptrCanPull = !isAnyScrollContainerScrolled(e.target);
      } catch (_) {
        ptrCanPull = false;
      }
    }, { passive: true, capture: true });

    window.addEventListener("touchmove", function (e) {
      try {
        if (!ptrCanPull) return;
        if (!e.touches || e.touches.length !== 1) {
          cancelPull();
          return;
        }
        if ((window.scrollY || 0) > 0 || (document.scrollingElement && document.scrollingElement.scrollTop > 0)) {
          cancelPull();
          return;
        }
        const touch = e.touches[0];
        const dx = touch.clientX - ptrStartX;
        const dy = touch.clientY - ptrStartY;

        if (dy < 0) {
          cancelPull();
          return;
        }

        if (dy > 15 && dy > Math.abs(dx) * 2.5) {
          ptrActive = true;
          const progress = Math.min(dy / 160, 1.2);
          if (Math.abs(progress - ptrLastSentProgress) >= 0.03 || (progress >= 1.0 && ptrLastSentProgress < 1.0)) {
            ptrLastSentProgress = progress;
            sendPullProgress(progress);
          }
        } else if (Math.abs(dx) > 15 && dy <= Math.abs(dx) * 2.5) {
          cancelPull();
        }
      } catch (_) {
        cancelPull();
      }
    }, { passive: true, capture: true });

    window.addEventListener("touchend", function (e) {
      try {
        if (!ptrCanPull) {
          cancelPull();
          return;
        }
        const touch = (e.changedTouches && e.changedTouches[0]) ? e.changedTouches[0] : null;
        const dy = touch ? (touch.clientY - ptrStartY) : 0;
        const dx = touch ? (touch.clientX - ptrStartX) : 0;
        const shouldTrigger = ptrCanPull &&
          ptrActive &&
          dy >= 160 &&
          dy > Math.abs(dx) * 2.5 &&
          (window.scrollY || 0) <= 0;

        ptrCanPull = false;
        ptrActive = false;
        ptrLastSentProgress = 0;

        if (shouldTrigger) {
          const p = ensureDownloadPort();
          if (p) {
            p.postMessage({ action: "triggerRefresh" });
          }
        } else {
          sendPullProgress(0);
        }
      } catch (_) {
        cancelPull();
      }
    }, { passive: true, capture: true });

    window.addEventListener("touchcancel", function () {
      cancelPull();
    }, { passive: true, capture: true });
  }
})();
