// sync trigger
(function () {
  "use strict";

  if (typeof browser === "undefined" || !browser.runtime || !browser.runtime.connectNative) {
    return;
  }

  let port = null;
  let isTranslating = false;
  let isConnecting = false;
  let nodeIdCounter = 0;

  // Registry for original texts, nodes, and translated results
  // Map: id -> { id, type: 'text'|'attr', node/element, attrName, orig, translated }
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

  function isTextNodeVisible(node) {
    if (!node || !node.nodeValue) return false;
    const raw = node.nodeValue;
    const trimmed = raw.trim();
    if (trimmed.length <= 1) return false;
    if (!hasLetters(trimmed)) return false;

    const parent = node.parentElement;
    if (!parent) return false;

    const tag = (parent.tagName || "").toUpperCase();
    if (IGNORED_TAGS.has(tag)) return false;
    if (parent.isContentEditable) return false;
    if (parent.closest && parent.closest('[translate="no"], .notranslate')) return false;

    return isElementVisible(parent);
  }

  function registerTextNode(node) {
    if (!node || textNodeIds.has(node)) return null;
    const id = ++nodeIdCounter;
    textNodeIds.set(node, id);
    const orig = node.nodeValue;
    const entry = {
      id: id,
      type: "text",
      node: node,
      orig: orig,
      translated: null
    };
    nodeMap.set(id, entry);
    return { id: id, text: orig.trim() };
  }

  function registerAttributes(el, itemsList) {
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
      if (trimmed.length <= 1 || !hasLetters(trimmed)) continue;

      const id = ++nodeIdCounter;
      attrMap.set(attr, id);
      const entry = {
        id: id,
        type: "attr",
        element: el,
        attrName: attr,
        orig: val,
        translated: null
      };
      nodeMap.set(id, entry);
      itemsList.push({ id: id, text: trimmed });
    }
  }

  function extractAll(maxNodes) {
    const items = [];
    if (!document.body) return items;

    try {
      const walker = document.createTreeWalker(
        document.body,
        NodeFilter.SHOW_TEXT,
        {
          acceptNode: function (node) {
            return isTextNodeVisible(node) ? NodeFilter.FILTER_ACCEPT : NodeFilter.FILTER_REJECT;
          }
        }
      );

      let current;
      let count = 0;
      const limit = maxNodes || 1200;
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
        registerAttributes(elements[i], items);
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
        if (mut.addedNodes && mut.addedNodes.length > 0) {
          for (let j = 0; j < mut.addedNodes.length; j++) {
            pendingAddedRoots.push(mut.addedNodes[j]);
          }
          hasAdditions = true;
        }
      }

      if (hasAdditions) {
        if (debounceTimer) clearTimeout(debounceTimer);
        debounceTimer = setTimeout(processPendingMutations, 300);
      }
    });

    observer.observe(document.body, { childList: true, subtree: true });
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
        if (isTextNodeVisible(root)) {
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
                return isTextNodeVisible(node) ? NodeFilter.FILTER_ACCEPT : NodeFilter.FILTER_REJECT;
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
          registerAttributes(root, newItems);
          const children = root.querySelectorAll("[placeholder], [title], [aria-label]");
          for (let c = 0; c < children.length; c++) {
            registerAttributes(children[c], newItems);
          }
        } catch (_) {}
      }
    }

    if (newItems.length > 0 && port) {
      port.postMessage({ action: "extracted", items: newItems, dynamic: true });
    }
  }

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
          entry.node.nodeValue = lead + translatedStr + trail;
          count++;
        }
      } else if (entry.type === "attr") {
        if (entry.element && entry.element.isConnected) {
          entry.element.setAttribute(entry.attrName, translatedStr);
          count++;
        }
      }
    }
    return count;
  }

  function restoreAll() {
    isTranslating = false;
    stopObserver();

    let count = 0;
    for (const entry of nodeMap.values()) {
      try {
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
    for (const entry of nodeMap.values()) {
      try {
        if (!entry.translated) continue;
        if (entry.type === "text" && entry.node && entry.node.isConnected) {
          const orig = entry.orig || "";
          const lead = (orig.match(/^\s*/) || [""])[0];
          const trail = (orig.match(/\s*$/) || [""])[0];
          entry.node.nodeValue = lead + entry.translated + trail;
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
      isTranslating = true;
      const items = extractAll();
      startObserver();
      if (port) {
        port.postMessage({ action: "extracted", items: items, dynamic: false });
      }
    } else if (action === "apply") {
      isTranslating = true;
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
  });
})();
