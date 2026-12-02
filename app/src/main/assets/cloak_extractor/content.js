(function () {
  "use strict";
  try {
    if (window !== window.top) return;
    if (typeof browser === "undefined" || !browser.runtime || !browser.runtime.connectNative) {
      return;
    }
    const port = browser.runtime.connectNative("cloakweb_extractor");
    port.onMessage.addListener(function (msg) {
      try {
        if (!msg || msg.type !== "extract_text") return;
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
      } catch (innerErr) {
        try {
          port.postMessage({
            type: "extracted_text",
            requestId: (msg && msg.requestId) || "",
            title: document.title || "",
            text: ""
          });
        } catch (_) {}
      }
    });
  } catch (_) {}
})();
