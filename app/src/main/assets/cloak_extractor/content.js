(function () {
  "use strict";
  try {
    if (window !== window.top) return;
    if (typeof browser === "undefined" || !browser.runtime || !browser.runtime.connectNative) {
      return;
    }

    function isVisibleInput(el) {
      if (!el || el.disabled || el.readOnly) return false;
      const type = (el.type || "text").toLowerCase();
      if (type === "hidden" || type === "submit" || type === "button" || type === "checkbox" || type === "radio" || type === "file" || type === "image" || type === "reset") {
        return false;
      }
      const style = window.getComputedStyle ? window.getComputedStyle(el) : null;
      if (style && (style.display === "none" || style.visibility === "hidden" || style.opacity === "0")) {
        return false;
      }
      const rect = el.getBoundingClientRect ? el.getBoundingClientRect() : null;
      if (rect && rect.width === 0 && rect.height === 0) return false;
      return true;
    }

    function setNativeValue(el, value) {
      try {
        el.focus();
        const proto = el.tagName === "TEXTAREA"
          ? window.HTMLTextAreaElement.prototype
          : window.HTMLInputElement.prototype;
        const descriptor = Object.getOwnPropertyDescriptor(proto, "value");
        if (descriptor && typeof descriptor.set === "function") {
          descriptor.set.call(el, value);
        } else {
          el.value = value;
        }
        el.dispatchEvent(new Event("input", { bubbles: true, cancelable: true }));
        el.dispatchEvent(new Event("change", { bubbles: true, cancelable: true }));
        el.dispatchEvent(new Event("blur", { bubbles: true }));
        return true;
      } catch (_) {
        try {
          el.value = value;
          el.dispatchEvent(new Event("input", { bubbles: true }));
          el.dispatchEvent(new Event("change", { bubbles: true }));
          return true;
        } catch (__) {
          return false;
        }
      }
    }

    function collectInputs(root) {
      const out = [];
      try {
        const nodes = root.querySelectorAll("input");
        for (let i = 0; i < nodes.length; i++) {
          out.push(nodes[i]);
        }
        const all = root.querySelectorAll("*");
        for (let j = 0; j < all.length; j++) {
          if (all[j].shadowRoot) {
            const nested = collectInputs(all[j].shadowRoot);
            for (let k = 0; k < nested.length; k++) out.push(nested[k]);
          }
        }
      } catch (_) {}
      return out;
    }

    function fieldHint(el) {
      const parts = [
        el.getAttribute("autocomplete") || "",
        el.name || "",
        el.id || "",
        el.placeholder || "",
        el.getAttribute("aria-label") || "",
        el.getAttribute("data-testid") || ""
      ];
      return parts.join(" ").toLowerCase();
    }

    function handleAutofillForm(msg) {
      const inputs = collectInputs(document).filter(isVisibleInput);
      const email = String(msg.email || "");
      const password = String(msg.password || "");
      const firstName = String(msg.firstName || "");
      const lastName = String(msg.lastName || "");
      const fullName = String(msg.fullName || "");
      const username = String(msg.username || "");

      let filledCount = 0;
      let filledEmail = false;
      const unmatchedTextInputs = [];

      for (let i = 0; i < inputs.length; i++) {
        const el = inputs[i];
        const type = (el.type || "text").toLowerCase();
        const hint = fieldHint(el);

        if (type === "password") {
          if (password && setNativeValue(el, password)) filledCount++;
          continue;
        }

        if (type === "email" || /e[-_]?mail|почт|mail\b/.test(hint)) {
          if (email && setNativeValue(el, email)) {
            filledCount++;
            filledEmail = true;
          }
          continue;
        }

        if (type === "text" || type === "search" || type === "") {
          if (/first[-_\s]?name|given[-_\s]?name|fname|\bимя\b/.test(hint)) {
            if (firstName && setNativeValue(el, firstName)) filledCount++;
          } else if (/last[-_\s]?name|family[-_\s]?name|surname|lname|фамил/.test(hint)) {
            if (lastName && setNativeValue(el, lastName)) filledCount++;
          } else if (/user[-_\s]?name|nick|login|handle|логин|ник/.test(hint)) {
            if (username && setNativeValue(el, username)) filledCount++;
          } else if (/full[-_\s]?name|your[-_\s]?name|\bname\b|фио/.test(hint)) {
            if (fullName && setNativeValue(el, fullName)) filledCount++;
          } else if (type === "text" || type === "") {
            unmatchedTextInputs.push(el);
          }
        }
      }

      // If no email input matched explicitly, fill first generic text field with email (common on login/signup forms)
      if (!filledEmail && unmatchedTextInputs.length > 0 && email) {
        if (setNativeValue(unmatchedTextInputs[0], email)) {
          filledCount++;
          filledEmail = true;
        }
        if (unmatchedTextInputs.length > 1 && username) {
          if (setNativeValue(unmatchedTextInputs[1], username)) filledCount++;
        }
      } else if (unmatchedTextInputs.length > 0 && filledCount > 0 && username) {
        if (setNativeValue(unmatchedTextInputs[0], username)) filledCount++;
      }

      return filledCount;
    }

    function handleFillOtp(msg) {
      const code = String(msg.code || "").trim();
      if (!code) return 0;

      const inputs = collectInputs(document).filter(isVisibleInput);

      // 1. Check for split single-character OTP inputs (e.g. 6 separate boxes with maxLength === 1)
      const singleCharBoxes = inputs.filter(function (el) {
        const type = (el.type || "text").toLowerCase();
        const maxLen = el.maxLength;
        const hint = fieldHint(el);
        return (type === "text" || type === "tel" || type === "number") &&
          (maxLen === 1 || /otp|digit|code|pin/.test(hint) && maxLen === 1);
      });
      if (singleCharBoxes.length >= code.length && singleCharBoxes.length <= 8) {
        let count = 0;
        for (let i = 0; i < code.length; i++) {
          if (setNativeValue(singleCharBoxes[i], code.charAt(i))) count++;
        }
        return count;
      }

      // 2. Look for explicit OTP / verification code input
      const otpInput = inputs.find(function (el) {
        const type = (el.type || "text").toLowerCase();
        if (type === "password" || type === "email") return false;
        const hint = fieldHint(el);
        return /one-time-code|otp|verify|confirm|code|token|pin|код/.test(hint);
      });
      if (otpInput) {
        return setNativeValue(otpInput, code) ? 1 : 0;
      }

      // 3. Currently focused visible input
      const active = document.activeElement;
      if (active && active.tagName === "INPUT" && isVisibleInput(active)) {
        return setNativeValue(active, code) ? 1 : 0;
      }

      // 4. First visible empty text/tel/number input
      const fallbackInput = inputs.find(function (el) {
        const type = (el.type || "text").toLowerCase();
        return (type === "text" || type === "tel" || type === "number") && !el.value;
      });
      if (fallbackInput) {
        return setNativeValue(fallbackInput, code) ? 1 : 0;
      }
      return 0;
    }

    const TRANSLATE_SKIP_TAGS = {
      SCRIPT: true,
      STYLE: true,
      NOSCRIPT: true,
      TEMPLATE: true,
      CODE: true,
      PRE: true,
      TEXTAREA: true,
      INPUT: true,
      SELECT: true,
      OPTION: true,
      SVG: true,
      MATH: true,
      IFRAME: true,
      CANVAS: true,
      HEAD: true,
      TITLE: true,
      META: true,
      LINK: true
    };
    const MAX_TRANSLATE_NODES = 260;

    function isElementVisibleForTranslation(el) {
      if (!el) return false;
      if (el.hidden) return false;
      if (el.getAttribute && el.getAttribute("aria-hidden") === "true") return false;
      try {
        const style = window.getComputedStyle ? window.getComputedStyle(el) : null;
        if (style) {
          if (style.display === "none" || style.visibility === "hidden" || style.visibility === "collapse" || style.opacity === "0") {
            return false;
          }
        }
        if (el.getClientRects && el.getClientRects().length === 0) {
          return false;
        }
      } catch (_) {}
      return true;
    }

    function handleCollectTranslatableNodes() {
      try {
        if (!document.body) return "[]";

        // If already translated, restore original first before re-collecting so originals stay clean
        if (window.__cloakTransActive && Array.isArray(window.__cloakTransNodes)) {
          handleRestoreTranslations();
        }

        const nodes = [];
        const payload = [];
        const walker = document.createTreeWalker(
          document.body,
          NodeFilter.SHOW_TEXT,
          {
            acceptNode: function (node) {
              try {
                if (!node || !node.nodeValue) return NodeFilter.FILTER_REJECT;
                const raw = node.nodeValue;
                const trimmed = raw.trim();
                if (trimmed.length < 2) return NodeFilter.FILTER_REJECT;
                if (/^[\d\s.,:;!?@#$%^&*()_+\-=\[\]{}|/\\<>~`'"•·—–…]+$/.test(trimmed)) {
                  return NodeFilter.FILTER_REJECT;
                }
                const parent = node.parentElement;
                if (!parent) return NodeFilter.FILTER_REJECT;
                if (TRANSLATE_SKIP_TAGS[parent.tagName]) return NodeFilter.FILTER_REJECT;
                if (parent.isContentEditable) return NodeFilter.FILTER_REJECT;
                if (parent.closest && parent.closest('[translate="no"], .notranslate, code, pre, script, style, noscript')) {
                  return NodeFilter.FILTER_REJECT;
                }
                if (!isElementVisibleForTranslation(parent)) {
                  return NodeFilter.FILTER_REJECT;
                }
                return NodeFilter.FILTER_ACCEPT;
              } catch (_) {
                return NodeFilter.FILTER_REJECT;
              }
            }
          }
        );

        let current;
        let idx = 0;
        while ((current = walker.nextNode()) && idx < MAX_TRANSLATE_NODES) {
          const orig = current.nodeValue;
          nodes.push({ node: current, orig: orig });
          payload.push({ i: idx, t: orig });
          idx++;
        }

        window.__cloakTransNodes = nodes;
        window.__cloakTransActive = false;
        return JSON.stringify(payload);
      } catch (_) {
        return "[]";
      }
    }

    function handleApplyTranslations(translationsJson) {
      try {
        const nodes = window.__cloakTransNodes;
        if (!Array.isArray(nodes) || nodes.length === 0) return 0;
        const map = typeof translationsJson === "string"
          ? JSON.parse(translationsJson)
          : (translationsJson || {});
        let applied = 0;
        for (let i = 0; i < nodes.length; i++) {
          const key = String(i);
          if (Object.prototype.hasOwnProperty.call(map, key)) {
            const entry = nodes[i];
            const translated = map[key];
            if (entry && entry.node && entry.node.isConnected && typeof translated === "string" && translated.trim().length > 0) {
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
        if (applied > 0) {
          window.__cloakTransActive = true;
        }
        return applied;
      } catch (_) {
        return 0;
      }
    }

    function handleRestoreTranslations() {
      try {
        const nodes = window.__cloakTransNodes;
        if (!Array.isArray(nodes) || nodes.length === 0) {
          window.__cloakTransActive = false;
          return 0;
        }
        let restored = 0;
        for (let i = 0; i < nodes.length; i++) {
          const entry = nodes[i];
          if (entry && entry.node && entry.node.isConnected) {
            entry.node.nodeValue = entry.orig;
            restored++;
          }
        }
        window.__cloakTransActive = false;
        return restored;
      } catch (_) {
        window.__cloakTransActive = false;
        return 0;
      }
    }

    const port = browser.runtime.connectNative("cloakweb_extractor");
    port.onMessage.addListener(function (msg) {
      try {
        if (!msg || !msg.type) return;

        if (msg.type === "extract_text") {
          const title = document.title || "";
          const rawText = document.body && typeof document.body.innerText === "string"
            ? document.body.innerText
            : "";
          const cleaned = rawText
            .replace(/\r\n/g, "\n")
            .replace(/\n{3,}/g, "\n\n")
            .trim()
            .slice(0, 24000);
          port.postMessage({
            type: "extracted_text",
            requestId: msg.requestId || "",
            title: title,
            text: cleaned
          });
        } else if (msg.type === "autofill_form") {
          const filledCount = handleAutofillForm(msg);
          port.postMessage({
            type: "autofill_result",
            requestId: msg.requestId || "",
            filledCount: filledCount
          });
        } else if (msg.type === "fill_otp") {
          const filledCount = handleFillOtp(msg);
          port.postMessage({
            type: "otp_result",
            requestId: msg.requestId || "",
            filledCount: filledCount
          });
        } else if (msg.type === "get_cookies") {
          port.postMessage({
            type: "cookies_result",
            requestId: msg.requestId || "",
            host: (window.location && window.location.hostname) ? String(window.location.hostname) : "",
            cookie: typeof document.cookie === "string" ? document.cookie : ""
          });
        } else if (msg.type === "translate_collect") {
          const segmentsJson = handleCollectTranslatableNodes();
          port.postMessage({
            type: "translate_nodes_result",
            requestId: msg.requestId || "",
            segmentsJson: segmentsJson
          });
        } else if (msg.type === "translate_apply") {
          const appliedCount = handleApplyTranslations(msg.translationsJson || "{}");
          port.postMessage({
            type: "translate_apply_result",
            requestId: msg.requestId || "",
            appliedCount: appliedCount
          });
        } else if (msg.type === "translate_restore") {
          const restoredCount = handleRestoreTranslations();
          port.postMessage({
            type: "translate_restore_result",
            requestId: msg.requestId || "",
            restoredCount: restoredCount
          });
        }
      } catch (innerErr) {
        try {
          if (msg && msg.type === "extract_text") {
            port.postMessage({
              type: "extracted_text",
              requestId: msg.requestId || "",
              title: document.title || "",
              text: ""
            });
          } else if (msg && (msg.type === "autofill_form" || msg.type === "fill_otp")) {
            port.postMessage({
              type: msg.type === "autofill_form" ? "autofill_result" : "otp_result",
              requestId: msg.requestId || "",
              filledCount: 0
            });
          } else if (msg && msg.type === "get_cookies") {
            port.postMessage({
              type: "cookies_result",
              requestId: msg.requestId || "",
              host: "",
              cookie: ""
            });
          } else if (msg && msg.type === "translate_collect") {
            port.postMessage({
              type: "translate_nodes_result",
              requestId: msg.requestId || "",
              segmentsJson: "[]"
            });
          } else if (msg && msg.type === "translate_apply") {
            port.postMessage({
              type: "translate_apply_result",
              requestId: msg.requestId || "",
              appliedCount: 0
            });
          } else if (msg && msg.type === "translate_restore") {
            port.postMessage({
              type: "translate_restore_result",
              requestId: msg.requestId || "",
              restoredCount: 0
            });
          }
        } catch (_) {}
      }
    });
  } catch (_) {}
})();
