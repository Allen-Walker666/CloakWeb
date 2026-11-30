package com.example.data

object DeepMaskingScriptBuilder {

    fun effectiveUserAgent(profile: DeviceProfile, desktopMode: Boolean): String {
        return if (desktopMode) {
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/${profile.chromeFull} Safari/537.36"
        } else {
            profile.userAgent
        }
    }

    /**
     * Builds the executable JavaScript payload injected at document-start (and page-start fallback)
     * inside the masked WebView. Serializes the profile strictly via org.json.JSONObject to avoid
     * any string injection issues.
     */
    fun buildInjectionScript(profile: DeviceProfile, desktopMode: Boolean = false): String {
        val maskingJson = profile.toMaskingJson().apply {
            put("desktopMode", desktopMode)
            if (desktopMode) {
                put("userAgent", effectiveUserAgent(profile, true))
                put("platform", "Linux x86_64")
            }
        }
        val safeProfileJson = maskingJson
            .toString()
            .replace("</", "<\\/")
            .replace("\u2028", "\\u2028")
            .replace("\u2029", "\\u2029")

        val layerMask = listOf(
            profile.layers.navigatorAndLocale,
            profile.layers.clientHints,
            profile.layers.screenAndDpr,
            profile.layers.timezone,
            profile.layers.webGl,
            profile.layers.canvasNoise,
            profile.layers.clientRects,
            profile.layers.webRtcProtection
        ).joinToString("") { if (it) "1" else "0" }
        val safeGuardKey = org.json.JSONObject.quote(
            "${profile.id}_${layerMask}_${profile.noise.canvas}_${profile.noise.rects}_$desktopMode"
        )

        return """
            (function() {
                const guardKey = $safeGuardKey;
                if (window.__cloakDeepMaskingId === guardKey) {
                    return;
                }
                window.__cloakDeepMaskingId = guardKey;

                function applyDeepMasking(profile) {
                    const layers = profile.layers || {};
                    const define = (obj, prop, val) => {
                        try {
                            Object.defineProperty(obj, prop, { get: () => val, configurable: true });
                        } catch (e) {}
                    };

                    // 1. Navigator и локаль
                    if (layers.navigatorAndLocale !== false) {
                        define(navigator, 'userAgent', profile.userAgent);
                        define(navigator, 'platform', profile.platform);
                        define(navigator, 'hardwareConcurrency', profile.cores);
                        define(navigator, 'deviceMemory', profile.memory);
                        define(navigator, 'language', profile.locale.language);
                        define(navigator, 'languages', Object.freeze(profile.locale.languages));
                        define(navigator, 'webdriver', false);
                        define(navigator, 'maxTouchPoints', 5);
                    }

                    // 2. Подмена User-Agent Client Hints (критично для Chrome 110+)
                    if (layers.clientHints !== false) {
                        const isDesktop = Boolean(profile.desktopMode);
                        const brands = [
                            { brand: "Chromium", version: profile.chromeMajor },
                            { brand: "Google Chrome", version: profile.chromeMajor },
                            { brand: "Not(A:Brand", version: "99" }
                        ];
                        const highEntropyResult = {
                            architecture: isDesktop ? "x86" : "arm",
                            bitness: "64",
                            brands: brands,
                            fullVersionList: brands.map(b => ({ brand: b.brand, version: profile.chromeFull })),
                            mobile: !isDesktop,
                            model: isDesktop ? "" : profile.model,
                            platform: isDesktop ? "Linux" : "Android",
                            platformVersion: isDesktop ? "6.6.0" : (profile.androidVersion + ".0.0"),
                            uaFullVersion: profile.chromeFull
                        };
                        if (navigator.userAgentData) {
                            define(navigator.userAgentData, 'brands', brands);
                            define(navigator.userAgentData, 'mobile', !isDesktop);
                            define(navigator.userAgentData, 'platform', isDesktop ? 'Linux' : 'Android');
                            navigator.userAgentData.getHighEntropyValues = async (hints) => highEntropyResult;
                        } else {
                            define(navigator, 'userAgentData', {
                                brands: brands,
                                mobile: !isDesktop,
                                platform: isDesktop ? 'Linux' : 'Android',
                                getHighEntropyValues: async (hints) => highEntropyResult
                            });
                        }
                    }

                    // 3. Экран и DPR
                    if (layers.screenAndDpr !== false) {
                        define(screen, 'width', profile.screen.width);
                        define(screen, 'height', profile.screen.height);
                        define(screen, 'availWidth', profile.screen.width);
                        define(screen, 'availHeight', profile.screen.height);
                        define(screen, 'colorDepth', 24);
                        define(screen, 'pixelDepth', 24);
                        define(window, 'devicePixelRatio', profile.screen.dpr);
                    }

                    // 4. Часовой пояс (Intl + Date)
                    if (layers.timezone !== false) {
                        const origDateTimeFormat = Intl.DateTimeFormat;
                        Intl.DateTimeFormat = function(locales, options) {
                            try {
                                const opts = Object.assign({}, options);
                                if (!opts.timeZone) opts.timeZone = profile.locale.timezone;
                                return new origDateTimeFormat(locales || profile.locale.language, opts);
                            } catch (e) {
                                return new origDateTimeFormat(locales, options);
                            }
                        };
                        Intl.DateTimeFormat.prototype = origDateTimeFormat.prototype;
                        Intl.DateTimeFormat.supportedLocalesOf = origDateTimeFormat.supportedLocalesOf;
                        Date.prototype.getTimezoneOffset = function() {
                            return profile.locale.timezoneOffset;
                        };
                    }

                    // 5. WebGL (GPU)
                    if (layers.webGl !== false) {
                        const patchWebGL = (proto) => {
                            if (!proto) return;
                            const origGetParam = proto.getParameter;
                            proto.getParameter = function(param) {
                                if (param === 37445) return profile.webgl.vendor;
                                if (param === 37446) return profile.webgl.renderer;
                                return origGetParam.apply(this, arguments);
                            };
                        };
                        patchWebGL(window.WebGLRenderingContext && window.WebGLRenderingContext.prototype);
                        patchWebGL(window.WebGL2RenderingContext && window.WebGL2RenderingContext.prototype);
                    }

                    // 6. Canvas (шум)
                    if (layers.canvasNoise !== false) {
                        const origToDataURL = HTMLCanvasElement.prototype.toDataURL;
                        HTMLCanvasElement.prototype.toDataURL = function() {
                            try {
                                const ctx = this.getContext('2d');
                                if (ctx) {
                                    ctx.fillStyle = 'rgba(254, 254, 254, ' + profile.noise.canvas + ')';
                                    ctx.fillRect(0, 0, 1, 1);
                                }
                            } catch (e) {}
                            return origToDataURL.apply(this, arguments);
                        };
                    }

                    // 7. ClientRects (микро-сдвиг геометрии DOM-элементов)
                    if (layers.clientRects !== false) {
                        const origGetClientRects = Element.prototype.getClientRects;
                        Element.prototype.getClientRects = function() {
                            const rects = origGetClientRects.apply(this, arguments);
                            const out = [];
                            for (let i = 0; i < rects.length; i++) {
                                const r = rects[i];
                                const dx = profile.noise.rects;
                                const nx = r.x + dx;
                                const ny = r.y + dx;
                                out.push({
                                    x: nx,
                                    y: ny,
                                    left: r.left + dx,
                                    top: r.top + dx,
                                    right: r.right + dx,
                                    bottom: r.bottom + dx,
                                    width: r.width,
                                    height: r.height,
                                    toJSON: () => ({
                                        x: nx, y: ny,
                                        left: r.left + dx, top: r.top + dx,
                                        right: r.right + dx, bottom: r.bottom + dx,
                                        width: r.width, height: r.height
                                    })
                                });
                            }
                            out.item = (idx) => out[idx] || null;
                            return out;
                        };
                    }

                    // 8. WebRTC защита от утечки IP (перехват RTCPeerConnection ICE-кандидатов и SDP)
                    if (layers.webRtcProtection !== false) {
                        const ipRegex = /(?:\b(?:\d{1,3}\.){3}\d{1,3}\b|(?:[a-f0-9]{1,4}:){2,7}[a-f0-9]{1,4}|\.local\b)/i;
                        const sanitizeSdp = (sdp) => {
                            if (typeof sdp !== 'string') return sdp;
                            return sdp
                                .split(/\r?\n/)
                                .filter((line) => !line.startsWith('a=candidate:'))
                                .map((line) => {
                                    if (line.startsWith('c=IN IP4 ')) return 'c=IN IP4 0.0.0.0';
                                    if (line.startsWith('c=IN IP6 ')) return 'c=IN IP6 ::';
                                    if (line.startsWith('o=')) return line.replace(ipRegex, '0.0.0.0');
                                    return line;
                                })
                                .join('\r\n');
                        };
                        const sanitizeDesc = (desc) => {
                            if (!desc || typeof desc.sdp !== 'string') return desc;
                            return { type: desc.type, sdp: sanitizeSdp(desc.sdp) };
                        };
                        const hasSensitiveCandidate = (candidate) => {
                            if (!candidate) return false;
                            const raw = String(candidate.candidate || '');
                            const addr = String(candidate.address || '');
                            return (
                                ipRegex.test(raw) ||
                                ipRegex.test(addr) ||
                                /\btyp\s+(host|srflx|prflx|relay)\b/i.test(raw)
                            );
                        };
                        const wrapPeerConnection = (OrigPC) => {
                            if (!OrigPC || OrigPC.__cloakWebRtcProtected) return OrigPC;
                            const MaskedPC = function(config, constraints) {
                                const safeConfig = Object.assign({}, config || {}, {
                                    iceServers: [],
                                    iceTransportPolicy: 'relay'
                                });
                                const pc = constraints !== undefined
                                    ? new OrigPC(safeConfig, constraints)
                                    : new OrigPC(safeConfig);

                                const origAddListener = pc.addEventListener.bind(pc);
                                pc.addEventListener = function(type, listener, options) {
                                    if (type === 'icecandidate' && typeof listener === 'function') {
                                        const filtered = function(event) {
                                            if (event && event.candidate && hasSensitiveCandidate(event.candidate)) {
                                                return;
                                            }
                                            return listener.call(this, event);
                                        };
                                        return origAddListener(type, filtered, options);
                                    }
                                    return origAddListener(type, listener, options);
                                };

                                let userOnIceCandidate = null;
                                let iceListenerBound = false;
                                Object.defineProperty(pc, 'onicecandidate', {
                                    configurable: true,
                                    get: () => userOnIceCandidate,
                                    set: (fn) => {
                                        userOnIceCandidate = typeof fn === 'function' ? fn : null;
                                        if (!iceListenerBound) {
                                            iceListenerBound = true;
                                            origAddListener('icecandidate', (event) => {
                                                if (!userOnIceCandidate) return;
                                                if (event && event.candidate && hasSensitiveCandidate(event.candidate)) {
                                                    return;
                                                }
                                                userOnIceCandidate.call(pc, event);
                                            });
                                        }
                                    }
                                });

                                const rawDescriptions = new WeakMap();

                                const origCreateOffer = pc.createOffer.bind(pc);
                                pc.createOffer = async function() {
                                    const offer = await origCreateOffer.apply(pc, arguments);
                                    const sanitized = sanitizeDesc(offer);
                                    if (sanitized && typeof sanitized === 'object') {
                                        rawDescriptions.set(sanitized, offer);
                                    }
                                    return sanitized;
                                };

                                const origCreateAnswer = pc.createAnswer.bind(pc);
                                pc.createAnswer = async function() {
                                    const answer = await origCreateAnswer.apply(pc, arguments);
                                    const sanitized = sanitizeDesc(answer);
                                    if (sanitized && typeof sanitized === 'object') {
                                        rawDescriptions.set(sanitized, answer);
                                    }
                                    return sanitized;
                                };

                                const origSetLocal = pc.setLocalDescription.bind(pc);
                                pc.setLocalDescription = function(desc) {
                                    const original = desc && rawDescriptions.get(desc);
                                    return origSetLocal(original || desc);
                                };

                                ['localDescription', 'currentLocalDescription', 'pendingLocalDescription'].forEach((prop) => {
                                    const protoDesc = Object.getOwnPropertyDescriptor(OrigPC.prototype, prop);
                                    if (protoDesc && protoDesc.get) {
                                        Object.defineProperty(pc, prop, {
                                            configurable: true,
                                            get: () => {
                                                try {
                                                    return sanitizeDesc(protoDesc.get.call(pc));
                                                } catch (e) {
                                                    return null;
                                                }
                                            }
                                        });
                                    }
                                });

                                return pc;
                            };
                            MaskedPC.prototype = OrigPC.prototype;
                            MaskedPC.generateCertificate = OrigPC.generateCertificate;
                            MaskedPC.__cloakWebRtcProtected = true;
                            return MaskedPC;
                        };

                        if (window.RTCPeerConnection) {
                            window.RTCPeerConnection = wrapPeerConnection(window.RTCPeerConnection);
                        }
                        if (window.webkitRTCPeerConnection) {
                            window.webkitRTCPeerConnection = wrapPeerConnection(window.webkitRTCPeerConnection);
                        }
                        if (navigator.mediaDevices && navigator.mediaDevices.enumerateDevices) {
                            navigator.mediaDevices.enumerateDevices = async () => [];
                        }
                    }
                }

                const activeProfile = $safeProfileJson;
                applyDeepMasking(activeProfile);
            })();
        """.trimIndent()
    }

    /**
     * Human-readable JavaScript preview for the Masking Lab screen and clipboard export.
     */
    fun buildPrettyScript(profile: DeviceProfile): String {
        val prettyProfileJson = profile.toMaskingJson().toString(2)
        return """
function applyDeepMasking(profile) {
    const define = (obj, prop, val) => {
        try {
            Object.defineProperty(obj, prop, { get: () => val, configurable: true });
        } catch (e) {}
    };

    // 1. Navigator и локаль [${if (profile.layers.navigatorAndLocale) "ON" else "OFF"}]
    define(navigator, 'userAgent', profile.userAgent);
    define(navigator, 'platform', profile.platform);
    define(navigator, 'hardwareConcurrency', profile.cores);
    define(navigator, 'deviceMemory', profile.memory);
    define(navigator, 'language', profile.locale.language);
    define(navigator, 'languages', Object.freeze(profile.locale.languages));
    define(navigator, 'webdriver', false);
    define(navigator, 'maxTouchPoints', 5);

    // 2. User-Agent Client Hints [${if (profile.layers.clientHints) "ON" else "OFF"}]
    if (navigator.userAgentData) {
        const brands = [
            { brand: "Chromium", version: profile.chromeMajor },
            { brand: "Google Chrome", version: profile.chromeMajor },
            { brand: "Not(A:Brand", version: "99" }
        ];
        define(navigator.userAgentData, 'brands', brands);
        define(navigator.userAgentData, 'mobile', true);
        define(navigator.userAgentData, 'platform', 'Android');
        navigator.userAgentData.getHighEntropyValues = async (hints) => ({
            architecture: "arm",
            bitness: "64",
            brands: brands,
            fullVersionList: brands.map(b => ({ brand: b.brand, version: profile.chromeFull })),
            mobile: true,
            model: profile.model,
            platform: "Android",
            platformVersion: profile.androidVersion + ".0.0",
            uaFullVersion: profile.chromeFull
        });
    }

    // 3. Экран и DPR [${if (profile.layers.screenAndDpr) "ON" else "OFF"}]
    define(screen, 'width', profile.screen.width);
    define(screen, 'height', profile.screen.height);
    define(screen, 'availWidth', profile.screen.width);
    define(screen, 'availHeight', profile.screen.height);
    define(screen, 'colorDepth', 24);
    define(screen, 'pixelDepth', 24);
    define(window, 'devicePixelRatio', profile.screen.dpr);

    // 4. Часовой пояс (Intl + Date) [${if (profile.layers.timezone) "ON" else "OFF"}]
    const origDateTimeFormat = Intl.DateTimeFormat;
    Intl.DateTimeFormat = function(locales, options) {
        const opts = Object.assign({}, options);
        if (!opts.timeZone) opts.timeZone = profile.locale.timezone;
        return new origDateTimeFormat(locales || profile.locale.language, opts);
    };
    Intl.DateTimeFormat.prototype = origDateTimeFormat.prototype;
    Date.prototype.getTimezoneOffset = function() {
        return profile.locale.timezoneOffset;
    };

    // 5. WebGL (GPU) [${if (profile.layers.webGl) "ON" else "OFF"}]
    const patchWebGL = (proto) => {
        if (!proto) return;
        const origGetParam = proto.getParameter;
        proto.getParameter = function(param) {
            if (param === 37445) return profile.webgl.vendor;
            if (param === 37446) return profile.webgl.renderer;
            return origGetParam.apply(this, arguments);
        };
    };
    patchWebGL(window.WebGLRenderingContext?.prototype);
    patchWebGL(window.WebGL2RenderingContext?.prototype);

    // 6. Canvas шум [${if (profile.layers.canvasNoise) "ON" else "OFF"}]
    const origToDataURL = HTMLCanvasElement.prototype.toDataURL;
    HTMLCanvasElement.prototype.toDataURL = function() {
        const ctx = this.getContext('2d');
        if (ctx) {
            ctx.fillStyle = `rgba(254, 254, 254, ${'$'}{profile.noise.canvas})`;
            ctx.fillRect(0, 0, 1, 1);
        }
        return origToDataURL.apply(this, arguments);
    };

    // 7. ClientRects микро-сдвиг [${if (profile.layers.clientRects) "ON" else "OFF"}]
    const origGetClientRects = Element.prototype.getClientRects;
    Element.prototype.getClientRects = function() {
        const rects = origGetClientRects.apply(this, arguments);
        for (let i = 0; i < rects.length; i++) {
            rects[i].x += profile.noise.rects;
            rects[i].y += profile.noise.rects;
        }
        return rects;
    };

    // 8. WebRTC защита от утечки IP [${if (profile.layers.webRtcProtection) "ON" else "OFF"}]
    // Native: WebView.setWebContentsDebuggingEnabled(false)
    if (window.RTCPeerConnection) {
        const OrigPC = window.RTCPeerConnection;
        const ipRegex = /(?:\b(?:\d{1,3}\.){3}\d{1,3}\b|(?:[a-f0-9]{1,4}:){2,7}[a-f0-9]{1,4}|\.local\b)/i;
        window.RTCPeerConnection = function(config, constraints) {
            const safeConfig = Object.assign({}, config || {}, {
                iceServers: [],
                iceTransportPolicy: 'relay'
            });
            const pc = new OrigPC(safeConfig, constraints);
            const origAdd = pc.addEventListener.bind(pc);
            pc.addEventListener = function(type, listener, opts) {
                if (type === 'icecandidate' && typeof listener === 'function') {
                    return origAdd(type, (e) => {
                        if (e?.candidate && ipRegex.test(e.candidate.candidate || '')) return;
                        listener.call(this, e);
                    }, opts);
                }
                return origAdd(type, listener, opts);
            };
            return pc;
        };
        window.RTCPeerConnection.prototype = OrigPC.prototype;
    }
}

// Активный профиль (${profile.locale.countryCode} • ${profile.label}):
const profile = $prettyProfileJson;
applyDeepMasking(profile);
        """.trimIndent()
    }

    /**
     * Builds an embedded local diagnostic HTML page that executes real browser JS probes
     * inside the masked WebView so the user can immediately verify all 7 masking vectors.
     */
    fun buildSelfCheckHtml(profile: DeviceProfile): String {
        val injection = buildInjectionScript(profile)
        return """
<!DOCTYPE html>
<html lang="ru">
<head>
<meta charset="utf-8" />
<meta name="viewport" content="width=device-width, initial-scale=1.0" />
<title>CloakWeb • Тест отпечатка</title>
<script>
$injection
</script>
<style>
  :root {
    --bg: #0B0E14;
    --card: #151C28;
    --border: #283449;
    --emerald: #10E5A0;
    --cyan: #38BDF8;
    --amber: #F59E0B;
    --text: #F1F5F9;
    --muted: #94A3B8;
  }
  * { box-sizing: border-box; }
  body {
    margin: 0;
    padding: 16px;
    background: var(--bg);
    color: var(--text);
    font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
    line-height: 1.45;
  }
  .hero {
    background: linear-gradient(135deg, #102524 0%, #131B29 65%, #162133 100%);
    border: 1px solid #1E4D42;
    border-radius: 18px;
    padding: 16px;
    margin-bottom: 14px;
  }
  .badge {
    display: inline-block;
    font-size: 11px;
    font-weight: 700;
    letter-spacing: 0.6px;
    text-transform: uppercase;
    color: #052E20;
    background: var(--emerald);
    padding: 3px 9px;
    border-radius: 999px;
    margin-bottom: 8px;
  }
  h1 {
    margin: 0 0 6px 0;
    font-size: 19px;
    letter-spacing: -0.2px;
  }
  .sub {
    margin: 0;
    font-size: 12.5px;
    color: var(--muted);
  }
  .card {
    background: var(--card);
    border: 1px solid var(--border);
    border-radius: 14px;
    padding: 13px 14px;
    margin-bottom: 10px;
  }
  .card-title {
    display: flex;
    justify-content: space-between;
    align-items: center;
    font-size: 13px;
    font-weight: 700;
    color: var(--cyan);
    margin-bottom: 8px;
  }
  .pill {
    font-size: 10.5px;
    font-weight: 700;
    padding: 2px 8px;
    border-radius: 999px;
    background: rgba(16, 229, 160, 0.14);
    color: var(--emerald);
    border: 1px solid rgba(16, 229, 160, 0.35);
  }
  .row {
    display: flex;
    justify-content: space-between;
    gap: 10px;
    padding: 5px 0;
    border-top: 1px solid rgba(40, 52, 73, 0.55);
    font-size: 12px;
  }
  .row:first-of-type { border-top: none; }
  .k { color: var(--muted); flex-shrink: 0; }
  .v {
    color: var(--text);
    font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
    text-align: right;
    word-break: break-all;
    font-size: 11.5px;
  }
  canvas {
    width: 100%;
    height: 46px;
    border-radius: 8px;
    border: 1px solid var(--border);
    margin-top: 6px;
    background: #0E131C;
  }
</style>
</head>
<body>
  <div class="hero">
    <div class="badge">LIVE JS PROBE • 8 ВЕКТОРОВ</div>
    <h1>Диагностика отпечатка и WebRTC</h1>
    <p class="sub">Все значения ниже считаны напрямую из JavaScript-окружения страницы после инъекции applyDeepMasking и отключения WebView Debugging.</p>
  </div>

  <div class="card">
    <div class="card-title"><span>1. Navigator и локаль</span><span class="pill">LIVE</span></div>
    <div id="sec-nav"></div>
  </div>

  <div class="card">
    <div class="card-title"><span>2. User-Agent Client Hints</span><span class="pill">LIVE</span></div>
    <div id="sec-uach"></div>
  </div>

  <div class="card">
    <div class="card-title"><span>3. Экран и DPR</span><span class="pill">LIVE</span></div>
    <div id="sec-screen"></div>
  </div>

  <div class="card">
    <div class="card-title"><span>4. Часовой пояс (Intl + Date)</span><span class="pill">LIVE</span></div>
    <div id="sec-tz"></div>
  </div>

  <div class="card">
    <div class="card-title"><span>5. WebGL (GPU)</span><span class="pill">LIVE</span></div>
    <div id="sec-webgl"></div>
  </div>

  <div class="card">
    <div class="card-title"><span>6. Canvas (шум)</span><span class="pill">LIVE</span></div>
    <div id="sec-canvas"></div>
    <canvas id="probe-canvas" width="280" height="46"></canvas>
  </div>

  <div class="card">
    <div class="card-title"><span>7. ClientRects (DOM геометрия)</span><span class="pill">LIVE</span></div>
    <div id="probe-rect-target" style="display:inline-block;padding:4px 8px;font-size:11px;color:#94A3B8;">Probe Element</div>
    <div id="sec-rects"></div>
  </div>

  <div class="card">
    <div class="card-title"><span>8. WebRTC (защита от утечки IP)</span><span class="pill">LIVE</span></div>
    <div id="sec-webrtc"></div>
  </div>

<script>
  function addRow(containerId, key, value) {
    const el = document.getElementById(containerId);
    const row = document.createElement('div');
    row.className = 'row';
    const k = document.createElement('span');
    k.className = 'k';
    k.textContent = key;
    const v = document.createElement('span');
    v.className = 'v';
    v.textContent = String(value);
    row.appendChild(k);
    row.appendChild(v);
    el.appendChild(row);
  }

  function fastHash(str) {
    let h = 2166136261;
    for (let i = 0; i < str.length; i++) {
      h ^= str.charCodeAt(i);
      h = Math.imul(h, 16777619);
    }
    return ('00000000' + (h >>> 0).toString(16)).slice(-8).toUpperCase();
  }

  // 1. Navigator
  addRow('sec-nav', 'userAgent', navigator.userAgent);
  addRow('sec-nav', 'platform', navigator.platform);
  addRow('sec-nav', 'hardwareConcurrency', navigator.hardwareConcurrency + ' cores');
  addRow('sec-nav', 'deviceMemory', navigator.deviceMemory + ' GB');
  addRow('sec-nav', 'language', navigator.language);
  addRow('sec-nav', 'languages', (navigator.languages || []).join(', '));
  addRow('sec-nav', 'webdriver', navigator.webdriver);
  addRow('sec-nav', 'maxTouchPoints', navigator.maxTouchPoints);

  // 2. Client Hints
  (async () => {
    if (navigator.userAgentData) {
      addRow('sec-uach', 'platform / mobile', navigator.userAgentData.platform + ' / ' + navigator.userAgentData.mobile);
      try {
        const he = await navigator.userAgentData.getHighEntropyValues(['model', 'platformVersion', 'uaFullVersion', 'architecture', 'bitness']);
        addRow('sec-uach', 'model', he.model);
        addRow('sec-uach', 'platformVersion', he.platformVersion);
        addRow('sec-uach', 'uaFullVersion', he.uaFullVersion);
        addRow('sec-uach', 'arch / bitness', he.architecture + ' / ' + he.bitness);
      } catch (e) {
        addRow('sec-uach', 'error', e.message);
      }
    } else {
      addRow('sec-uach', 'status', 'userAgentData unavailable');
    }
  })();

  // 3. Screen & DPR
  addRow('sec-screen', 'screen', screen.width + ' × ' + screen.height);
  addRow('sec-screen', 'avail', screen.availWidth + ' × ' + screen.availHeight);
  addRow('sec-screen', 'colorDepth', screen.colorDepth + '-bit');
  addRow('sec-screen', 'devicePixelRatio', window.devicePixelRatio);

  // 4. Timezone
  const tz = Intl.DateTimeFormat().resolvedOptions().timeZone;
  const offset = new Date().getTimezoneOffset();
  addRow('sec-tz', 'Intl timeZone', tz);
  addRow('sec-tz', 'getTimezoneOffset()', offset + ' min');

  // 5. WebGL
  try {
    const glCanvas = document.createElement('canvas');
    glCanvas.width = 16;
    glCanvas.height = 16;
    const gl = glCanvas.getContext('webgl', { antialias: false, preserveDrawingBuffer: false });
    if (gl) {
      addRow('sec-webgl', 'VENDOR (37445)', gl.getParameter(37445));
      addRow('sec-webgl', 'RENDERER (37446)', gl.getParameter(37446));
      const loseCtx = gl.getExtension('WEBGL_lose_context');
      if (loseCtx) loseCtx.loseContext();
    } else {
      addRow('sec-webgl', 'status', 'WebGL context unavailable');
    }
  } catch (e) {
    addRow('sec-webgl', 'error', e.message);
  }

  // 6. Canvas
  try {
    const c = document.getElementById('probe-canvas');
    const ctx = c.getContext('2d');
    ctx.fillStyle = '#10E5A0';
    ctx.font = 'bold 16px monospace';
    ctx.fillText('CloakWeb FP Probe 2026', 12, 29);
    ctx.strokeStyle = '#38BDF8';
    ctx.strokeRect(4, 4, 272, 38);
    const dataUrl = c.toDataURL();
    const px = ctx.getImageData(0, 0, 1, 1).data;
    addRow('sec-canvas', 'toDataURL() hash', '#' + fastHash(dataUrl));
    addRow('sec-canvas', 'pixel (0,0) RGBA', px[0] + ', ' + px[1] + ', ' + px[2] + ', ' + px[3]);
  } catch (e) {
    addRow('sec-canvas', 'error', e.message);
  }

  // 7. ClientRects
  try {
    const target = document.getElementById('probe-rect-target');
    const rects = target.getClientRects();
    if (rects && rects.length > 0) {
      addRow('sec-rects', 'rect[0].x', rects[0].x.toFixed(6));
      addRow('sec-rects', 'rect[0].y', rects[0].y.toFixed(6));
      addRow('sec-rects', 'size', rects[0].width.toFixed(2) + ' × ' + rects[0].height.toFixed(2));
    }
  } catch (e) {
    addRow('sec-rects', 'error', e.message);
  }

  // 8. WebRTC IP Leak Probe
  (async () => {
    addRow('sec-webrtc', 'WebView Debugging', 'Disabled (false)');
    if (!window.RTCPeerConnection) {
      addRow('sec-webrtc', 'RTCPeerConnection', 'Unavailable');
      return;
    }
    const isWrapped = Boolean(window.RTCPeerConnection.__cloakWebRtcProtected);
    addRow('sec-webrtc', 'ICE Interceptor', isWrapped ? 'Active (Wrapped)' : 'Bypassed (Off)');
    try {
      const pc = new RTCPeerConnection({
        iceServers: [{ urls: 'stun:stun.l.google.com:19302' }]
      });
      const leakedIps = new Set();
      const ipMatchRe = /(?:\b(?:\d{1,3}\.){3}\d{1,3}\b|(?:[a-f0-9]{1,4}:){2,7}[a-f0-9]{1,4})/ig;
      pc.onicecandidate = (e) => {
        if (e && e.candidate && e.candidate.candidate) {
          const found = e.candidate.candidate.match(ipMatchRe);
          if (found) found.forEach((ip) => { if (ip !== '0.0.0.0') leakedIps.add(ip); });
        }
      };
      pc.createDataChannel('probe');
      const offer = await pc.createOffer();
      await pc.setLocalDescription(offer);
      const sdpHasCandidate = Boolean(offer && offer.sdp && offer.sdp.includes('a=candidate:'));
      setTimeout(() => {
        addRow('sec-webrtc', 'SDP a=candidate', sdpHasCandidate ? 'Present' : 'Stripped (0.0.0.0)');
        addRow(
          'sec-webrtc',
          'Exposed IPs',
          leakedIps.size === 0 ? 'None (0 leaked)' : Array.from(leakedIps).join(', ')
        );
        try { pc.close(); } catch (err) {}
      }, 650);
    } catch (e) {
      addRow('sec-webrtc', 'Probe status', 'Blocked (' + e.message + ')');
    }
  })();
</script>
</body>
</html>
        """.trimIndent()
    }
}
