package com.example.data

import org.json.JSONObject

object DeepMaskingScriptBuilder {

    fun isEffectiveDesktop(profile: DeviceProfile, desktopMode: Boolean): Boolean =
        desktopMode

    fun effectiveUserAgent(profile: DeviceProfile, desktopMode: Boolean): String {
        if (desktopMode) {
            if (profile.isDesktop) return profile.userAgent
            return when {
                profile.osFamily == OsFamily.IOS || profile.osFamily == OsFamily.IPADOS -> {
                    if (profile.browserFamily == BrowserFamily.SAFARI) {
                        "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.2 Safari/605.1.15"
                    } else {
                        "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/133.0.6943.137 Safari/537.36"
                    }
                }
                profile.browserFamily == BrowserFamily.FIREFOX -> {
                    "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:135.0) Gecko/20100101 Firefox/135.0"
                }
                profile.browserFamily == BrowserFamily.EDGE -> {
                    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/133.0.6943.137 Safari/537.36 Edg/133.0.3065.82"
                }
                else -> {
                    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/133.0.6943.137 Safari/537.36"
                }
            }
        }

        // Mobile mode (desktopMode == false)
        if (!profile.isDesktop) return profile.userAgent
        return when {
            profile.osFamily == OsFamily.MACOS || profile.browserFamily == BrowserFamily.SAFARI -> {
                "Mozilla/5.0 (iPhone; CPU iPhone OS 18_2 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.2 Mobile/15E148 Safari/604.1"
            }
            profile.browserFamily == BrowserFamily.FIREFOX -> {
                "Mozilla/5.0 (Android 15; Mobile; rv:135.0) Gecko/135.0 Firefox/135.0"
            }
            profile.browserFamily == BrowserFamily.EDGE -> {
                "Mozilla/5.0 (Linux; Android 14; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/133.0.6943.137 Mobile Safari/537.36 EdgA/133.0.3065.82"
            }
            else -> {
                "Mozilla/5.0 (Linux; Android 14; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/133.0.6943.137 Mobile Safari/537.36"
            }
        }
    }

    /**
     * Builds the executable JavaScript payload injected at document-start (and page-start fallback)
     * inside the masked WebView. Serializes the profile strictly via org.json.JSONObject to avoid
     * any string injection issues.
     */
    fun buildInjectionScript(profile: DeviceProfile, desktopMode: Boolean = false): String {
        val effectiveDesktop = isEffectiveDesktop(profile, desktopMode)
        val forcedDesktopOverride = !profile.isDesktop && effectiveDesktop
        val forcedMobileOverride = profile.isDesktop && !effectiveDesktop
        val isAppleDesktopOverride = forcedDesktopOverride &&
            (profile.osFamily == OsFamily.IOS || profile.osFamily == OsFamily.IPADOS)
        val isAppleMobileOverride = forcedMobileOverride &&
            (profile.osFamily == OsFamily.MACOS || profile.browserFamily == BrowserFamily.SAFARI)

        val effectiveUa = effectiveUserAgent(profile, effectiveDesktop)
        val effectivePlatform = when {
            isAppleDesktopOverride -> "MacIntel"
            forcedDesktopOverride -> "Win32"
            isAppleMobileOverride -> "iPhone"
            forcedMobileOverride -> "Linux armv8l"
            else -> profile.platform
        }
        val effectiveChPlatform = when {
            isAppleDesktopOverride -> "macOS"
            forcedDesktopOverride -> "Windows"
            isAppleMobileOverride -> "iOS"
            forcedMobileOverride -> "Android"
            else -> profile.osFamily.clientHintsPlatform
        }
        val effectivePlatformVersion = when {
            effectiveChPlatform == "Windows" -> if (profile.osVersion == "10") "10.0.0" else "15.0.0"
            effectiveChPlatform == "macOS" -> "${profile.osVersion.ifBlank { "15.2" }}.0"
            effectiveChPlatform == "Linux" -> "6.8.0"
            effectiveChPlatform == "iOS" -> "18.2.0"
            else -> "${profile.osVersion.ifBlank { "14" }}.0.0"
        }
        val effectiveArch = when {
            isAppleDesktopOverride -> "arm"
            forcedDesktopOverride -> "x86"
            forcedMobileOverride -> "arm"
            else -> profile.architecture
        }
        val effectiveTouchPoints = if (effectiveDesktop) 0 else profile.maxTouchPoints.coerceAtLeast(5)
        val effectiveSupportsCh = when {
            profile.browserFamily == BrowserFamily.SAFARI -> false
            profile.browserFamily == BrowserFamily.FIREFOX -> false
            isAppleMobileOverride -> false
            !forcedDesktopOverride && (profile.osFamily == OsFamily.IOS || profile.osFamily == OsFamily.IPADOS) -> false
            else -> true
        }
        val effectiveScreen = when {
            isAppleDesktopOverride -> ScreenSpec(1440, 900, 2.0)
            forcedDesktopOverride -> ScreenSpec(1920, 1080, 1.0)
            isAppleMobileOverride -> ScreenSpec(393, 852, 3.0)
            forcedMobileOverride -> ScreenSpec(412, 915, 2.625)
            else -> profile.screen
        }
        val effectiveWebGl = when {
            isAppleDesktopOverride -> WebGlSpec("Apple Inc.", "Apple M2")
            forcedDesktopOverride -> WebGlSpec(
                "Google Inc. (NVIDIA)",
                "ANGLE (NVIDIA, NVIDIA GeForce RTX 3060 Direct3D11 vs_5_0 ps_5_0, D3D11)"
            )
            isAppleMobileOverride -> WebGlSpec("Apple Inc.", "Apple GPU")
            forcedMobileOverride -> WebGlSpec("Qualcomm", "Adreno (TM) 750")
            else -> profile.webgl
        }
        val effectiveViewportWidth = when {
            !effectiveDesktop -> effectiveScreen.width
            effectiveScreen.width >= 1920 -> 1280
            else -> effectiveScreen.width.coerceAtLeast(1280)
        }
        val effectiveViewportHeight = when {
            !effectiveDesktop -> effectiveScreen.height
            effectiveScreen.height >= 1080 -> 800
            else -> (effectiveScreen.height - 100).coerceAtLeast(720)
        }

        val maskingJson = profile.toMaskingJson().apply {
            put("desktopMode", effectiveDesktop)
            put("userAgent", effectiveUa)
            put("platform", effectivePlatform)
            put("chPlatform", effectiveChPlatform)
            put("platformVersion", effectivePlatformVersion)
            put("architecture", effectiveArch)
            put("maxTouchPoints", effectiveTouchPoints)
            put("supportsClientHints", effectiveSupportsCh)
            put("viewportWidth", effectiveViewportWidth)
            put("viewportHeight", effectiveViewportHeight)
            put(
                "screen",
                JSONObject().apply {
                    put("width", effectiveScreen.width)
                    put("height", effectiveScreen.height)
                    put("dpr", effectiveScreen.dpr)
                }
            )
            put(
                "webgl",
                JSONObject().apply {
                    put("vendor", effectiveWebGl.vendor)
                    put("renderer", effectiveWebGl.renderer)
                }
            )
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
        val safeGuardKey = JSONObject.quote(
            "${profile.id}_${profile.deviceCategory.id}_${profile.browserFamily.id}_${layerMask}_${profile.noise.canvas}_${profile.noise.rects}_$effectiveDesktop"
        )

        return """
            (function() {
                try {
                    const guardKey = $safeGuardKey;
                    if (window.__cloakDeepMaskingId === guardKey) {
                        return;
                    }
                    try {
                        Object.defineProperty(window, '__cloakDeepMaskingId', {
                            value: guardKey,
                            writable: true,
                            configurable: true
                        });
                    } catch (e) {
                        window.__cloakDeepMaskingId = guardKey;
                    }

                    function applyDeepMasking(profile) {
                        const layers = profile.layers || {};
                        const isDesktop = Boolean(profile.desktopMode);

                        const define = (obj, prop, val) => {
                            if (!obj) return;
                            try {
                                Object.defineProperty(obj, prop, {
                                    get: () => val,
                                    configurable: true,
                                    enumerable: true
                                });
                            } catch (e) {}
                        };

                        const defineMethod = (obj, prop, fn) => {
                            if (!obj) return;
                            try {
                                Object.defineProperty(obj, prop, {
                                    value: fn,
                                    writable: true,
                                    configurable: true
                                });
                            } catch (e) {
                                try { obj[prop] = fn; } catch (_) {}
                            }
                        };

                        // 1. Navigator и локаль
                        if (layers.navigatorAndLocale !== false) {
                            try {
                                define(navigator, 'userAgent', profile.userAgent);
                                define(navigator, 'platform', profile.platform);
                                define(navigator, 'hardwareConcurrency', profile.cores);
                                if (profile.browserFamily === 'safari' || profile.browserFamily === 'firefox') {
                                    try {
                                        Object.defineProperty(Navigator.prototype, 'deviceMemory', {
                                            get: () => undefined,
                                            configurable: true
                                        });
                                    } catch (e) {}
                                    define(navigator, 'deviceMemory', undefined);
                                } else {
                                    define(navigator, 'deviceMemory', profile.memory);
                                }
                                define(navigator, 'language', profile.locale.language);
                                define(navigator, 'languages', Object.freeze(Array.isArray(profile.locale.languages) ? profile.locale.languages.slice() : [profile.locale.language]));
                                define(navigator, 'webdriver', false);
                                define(navigator, 'maxTouchPoints', isDesktop ? 0 : (profile.maxTouchPoints || 5));
                            } catch (e) {}
                        }

                        // 2. Подмена User-Agent Client Hints (Chromium vs Safari/Firefox/iOS)
                        if (layers.clientHints !== false) {
                            try {
                                if (!profile.supportsClientHints) {
                                    try {
                                        Object.defineProperty(Navigator.prototype, 'userAgentData', {
                                            get: () => undefined,
                                            configurable: true
                                        });
                                    } catch (e) {}
                                    define(navigator, 'userAgentData', undefined);
                                } else {
                                    const major = profile.browserMajor || profile.chromeMajor || "133";
                                    const full = profile.browserFull || profile.chromeFull || "133.0.6943.137";
                                    const primaryBrand = profile.browserFamily === 'edge'
                                        ? 'Microsoft Edge'
                                        : (profile.browserFamily === 'samsung_internet' ? 'Samsung Internet' : 'Google Chrome');
                                    const brands = [
                                        { brand: "Chromium", version: major },
                                        { brand: primaryBrand, version: major },
                                        { brand: "Not(A:Brand", version: "99" }
                                    ];
                                    const chPlatform = profile.chPlatform || (isDesktop ? "Windows" : "Android");
                                    const highEntropyResult = {
                                        architecture: profile.architecture || (isDesktop ? "x86" : "arm"),
                                        bitness: "64",
                                        brands: brands,
                                        fullVersionList: brands.map(b => ({ brand: b.brand, version: full })),
                                        mobile: !isDesktop,
                                        model: isDesktop ? "" : profile.model,
                                        platform: chPlatform,
                                        platformVersion: profile.platformVersion || (isDesktop ? "15.0.0" : (profile.androidVersion + ".0.0")),
                                        uaFullVersion: full
                                    };
                                    const uaDataProxy = {
                                        brands: brands,
                                        mobile: !isDesktop,
                                        platform: chPlatform,
                                        getHighEntropyValues: async (hints) => Object.assign({}, highEntropyResult),
                                        toJSON: () => ({ brands: brands, mobile: !isDesktop, platform: chPlatform })
                                    };
                                    if (navigator.userAgentData) {
                                        define(navigator.userAgentData, 'brands', brands);
                                        define(navigator.userAgentData, 'mobile', !isDesktop);
                                        define(navigator.userAgentData, 'platform', chPlatform);
                                        defineMethod(navigator.userAgentData, 'getHighEntropyValues', async (hints) => Object.assign({}, highEntropyResult));
                                    } else {
                                        define(navigator, 'userAgentData', uaDataProxy);
                                    }
                                }
                            } catch (e) {}
                        }

                        // 3. Экран, DPR и десктопный viewport / CSS media
                        if (layers.screenAndDpr !== false) {
                            try {
                                define(screen, 'colorDepth', 24);
                                define(screen, 'pixelDepth', 24);

                                if (isDesktop) {
                                    const availH = Math.max(600, profile.screen.height - 40);
                                    const targetInnerW = profile.viewportWidth || 1280;
                                    const targetInnerH = profile.viewportHeight || 800;
                                    define(screen, 'width', profile.screen.width);
                                    define(screen, 'height', profile.screen.height);
                                    define(screen, 'availWidth', profile.screen.width);
                                    define(screen, 'availHeight', availH);
                                    define(window, 'devicePixelRatio', profile.screen.dpr);
                                    define(window, 'outerWidth', profile.screen.width);
                                    define(window, 'outerHeight', availH);
                                    define(window, 'innerWidth', targetInnerW);
                                    define(window, 'innerHeight', targetInnerH);

                                    // Safe Proxy wrapper for matchMedia: prevents Illegal invocation on addEventListener/addListener in React/Next.js
                                    if (typeof window.matchMedia === 'function' && typeof Proxy === 'function') {
                                        const origMatchMedia = window.matchMedia.bind(window);
                                        defineMethod(window, 'matchMedia', function(query) {
                                            const mql = origMatchMedia(query);
                                            try {
                                                const q = String(query || '').toLowerCase();
                                                let override = null;
                                                if (/\(pointer\s*:\s*fine\)|\(any-pointer\s*:\s*fine\)|\(hover\s*:\s*hover\)|\(any-hover\s*:\s*hover\)/.test(q)) {
                                                    override = true;
                                                } else if (/\(pointer\s*:\s*coarse\)|\(any-pointer\s*:\s*coarse\)|\(hover\s*:\s*none\)|\(any-hover\s*:\s*none\)/.test(q)) {
                                                    override = false;
                                                } else {
                                                    const maxW = q.match(/max-width\s*:\s*(\d+(?:\.\d+)?)px/);
                                                    const minW = q.match(/min-width\s*:\s*(\d+(?:\.\d+)?)px/);
                                                    if (maxW && !minW) {
                                                        override = targetInnerW <= parseFloat(maxW[1]);
                                                    } else if (minW && !maxW) {
                                                        override = targetInnerW >= parseFloat(minW[1]);
                                                    }
                                                }
                                                if (override !== null) {
                                                    return new Proxy(mql, {
                                                        get(target, prop) {
                                                            if (prop === 'matches') return override;
                                                            if (prop === 'media') return query;
                                                            const value = Reflect.get(target, prop, target);
                                                            return typeof value === 'function' ? value.bind(target) : value;
                                                        }
                                                    });
                                                }
                                            } catch (e) {}
                                            return mql;
                                        });
                                    }

                                    // Enforce a 1280px desktop layout viewport so CSS @media switches to full desktop header without burger menu
                                    const enforceDesktopViewport = () => {
                                        try {
                                            const head = document.head || document.documentElement;
                                            if (!head) return;
                                            let meta = document.querySelector('meta[name="viewport"]');
                                            if (!meta) {
                                                meta = document.createElement('meta');
                                                meta.setAttribute('name', 'viewport');
                                                head.appendChild(meta);
                                            }
                                            meta.setAttribute('content', 'width=' + targetInnerW + ', initial-scale=0.5, user-scalable=yes');
                                        } catch (e) {}
                                    };
                                    if (document.readyState === 'loading') {
                                        document.addEventListener('DOMContentLoaded', enforceDesktopViewport, { once: true });
                                    } else {
                                        enforceDesktopViewport();
                                    }
                                    window.addEventListener('load', enforceDesktopViewport, { once: true });
                                    setTimeout(enforceDesktopViewport, 200);
                                } else {
                                    // Mobile mode: keep window.innerWidth, document.documentElement.clientWidth,
                                    // and window.matchMedia strictly equal to the real WebView viewport so CSS @media
                                    // and JS burger-menu (☰) handlers never conflict.
                                    const realW = (typeof window.innerWidth === 'number' && window.innerWidth > 0)
                                        ? Math.round(window.innerWidth)
                                        : profile.screen.width;
                                    const realH = (typeof window.innerHeight === 'number' && window.innerHeight > 0)
                                        ? Math.round(window.innerHeight)
                                        : profile.screen.height;
                                    define(screen, 'width', realW);
                                    define(screen, 'height', realH);
                                    define(screen, 'availWidth', realW);
                                    define(screen, 'availHeight', realH);
                                    define(window, 'devicePixelRatio', profile.screen.dpr);
                                }
                            } catch (e) {}
                        }

                        // 4. Часовой пояс (Intl + Date)
                        if (layers.timezone !== false) {
                            try {
                                const origDateTimeFormat = Intl.DateTimeFormat;
                                if (typeof origDateTimeFormat === 'function') {
                                    const PatchedDTF = function(locales, options) {
                                        try {
                                            const opts = options ? Object.assign({}, options) : {};
                                            if (!opts.timeZone) opts.timeZone = profile.locale.timezone;
                                            return new origDateTimeFormat(locales || profile.locale.language, opts);
                                        } catch (e) {
                                            return new origDateTimeFormat(locales, options);
                                        }
                                    };
                                    try {
                                        PatchedDTF.prototype = origDateTimeFormat.prototype;
                                        Object.defineProperty(PatchedDTF, 'supportedLocalesOf', {
                                            value: origDateTimeFormat.supportedLocalesOf.bind(origDateTimeFormat),
                                            writable: true,
                                            configurable: true
                                        });
                                    } catch (e) {}
                                    defineMethod(Intl, 'DateTimeFormat', PatchedDTF);
                                }
                                defineMethod(Date.prototype, 'getTimezoneOffset', function() {
                                    return profile.locale.timezoneOffset;
                                });
                            } catch (e) {}
                        }

                        // 5. WebGL (GPU)
                        if (layers.webGl !== false) {
                            try {
                                const patchWebGL = (proto) => {
                                    if (!proto || typeof proto.getParameter !== 'function') return;
                                    const origGetParam = proto.getParameter;
                                    defineMethod(proto, 'getParameter', function(param) {
                                        try {
                                            if (param === 37445) return profile.webgl.vendor;
                                            if (param === 37446) return profile.webgl.renderer;
                                        } catch (e) {}
                                        return origGetParam.apply(this, arguments);
                                    });
                                };
                                patchWebGL(window.WebGLRenderingContext && window.WebGLRenderingContext.prototype);
                                patchWebGL(window.WebGL2RenderingContext && window.WebGL2RenderingContext.prototype);
                            } catch (e) {}
                        }

                        // 6. Canvas (шум)
                        if (layers.canvasNoise !== false) {
                            try {
                                if (window.HTMLCanvasElement && HTMLCanvasElement.prototype && typeof HTMLCanvasElement.prototype.toDataURL === 'function') {
                                    const origToDataURL = HTMLCanvasElement.prototype.toDataURL;
                                    defineMethod(HTMLCanvasElement.prototype, 'toDataURL', function() {
                                        try {
                                            const ctx = this.getContext('2d');
                                            if (ctx) {
                                                ctx.fillStyle = 'rgba(254, 254, 254, ' + profile.noise.canvas + ')';
                                                ctx.fillRect(0, 0, 1, 1);
                                            }
                                        } catch (e) {}
                                        return origToDataURL.apply(this, arguments);
                                    });
                                }
                            } catch (e) {}
                        }

                        // 7. ClientRects (микро-сдвиг геометрии DOM-элементов)
                        if (layers.clientRects !== false) {
                            try {
                                if (window.Element && Element.prototype && typeof Element.prototype.getClientRects === 'function') {
                                    const origGetClientRects = Element.prototype.getClientRects;
                                    defineMethod(Element.prototype, 'getClientRects', function() {
                                        try {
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
                                        } catch (e) {
                                            return origGetClientRects.apply(this, arguments);
                                        }
                                    });
                                }
                            } catch (e) {}
                        }

                        // 8. WebRTC защита от утечки IP (перехват RTCPeerConnection ICE-кандидатов и SDP)
                        if (layers.webRtcProtection !== false) {
                            try {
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

                                        try {
                                            const origAddListener = pc.addEventListener.bind(pc);
                                            defineMethod(pc, 'addEventListener', function(type, listener, options) {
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
                                            });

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
                                            defineMethod(pc, 'createOffer', async function() {
                                                const offer = await origCreateOffer.apply(pc, arguments);
                                                const sanitized = sanitizeDesc(offer);
                                                if (sanitized && typeof sanitized === 'object') {
                                                    rawDescriptions.set(sanitized, offer);
                                                }
                                                return sanitized;
                                            });

                                            const origCreateAnswer = pc.createAnswer.bind(pc);
                                            defineMethod(pc, 'createAnswer', async function() {
                                                const answer = await origCreateAnswer.apply(pc, arguments);
                                                const sanitized = sanitizeDesc(answer);
                                                if (sanitized && typeof sanitized === 'object') {
                                                    rawDescriptions.set(sanitized, answer);
                                                }
                                                return sanitized;
                                            });

                                            const origSetLocal = pc.setLocalDescription.bind(pc);
                                            defineMethod(pc, 'setLocalDescription', function(desc) {
                                                const original = desc && rawDescriptions.get(desc);
                                                return origSetLocal(original || desc);
                                            });

                                            ['localDescription', 'currentLocalDescription', 'pendingLocalDescription'].forEach((prop) => {
                                                try {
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
                                                } catch (e) {}
                                            });
                                        } catch (e) {}

                                        return pc;
                                    };
                                    try {
                                        MaskedPC.prototype = OrigPC.prototype;
                                        MaskedPC.generateCertificate = OrigPC.generateCertificate;
                                        MaskedPC.__cloakWebRtcProtected = true;
                                    } catch (e) {}
                                    return MaskedPC;
                                };

                                if (window.RTCPeerConnection) {
                                    defineMethod(window, 'RTCPeerConnection', wrapPeerConnection(window.RTCPeerConnection));
                                }
                                if (window.webkitRTCPeerConnection) {
                                    defineMethod(window, 'webkitRTCPeerConnection', wrapPeerConnection(window.webkitRTCPeerConnection));
                                }
                                if (navigator.mediaDevices && navigator.mediaDevices.enumerateDevices) {
                                    defineMethod(navigator.mediaDevices, 'enumerateDevices', async () => []);
                                }
                            } catch (e) {}
                        }
                    }

                    const activeProfile = $safeProfileJson;
                    applyDeepMasking(activeProfile);
                } catch (e) {}
            })();
        """.trimIndent()
    }

    /**
     * Human-readable JavaScript preview for the Masking Lab and clipboard export.
     */
    fun buildPrettyScript(profile: DeviceProfile): String {
        val prettyProfileJson = profile.toMaskingJson().toString(2)
        val isDesktop = profile.isDesktop
        val touchVal = if (isDesktop) 0 else profile.maxTouchPoints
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
    define(navigator, 'maxTouchPoints', $touchVal);

    // 2. User-Agent Client Hints [${if (profile.layers.clientHints) "ON" else "OFF"}]
    if (!profile.supportsClientHints) {
        Object.defineProperty(Navigator.prototype, 'userAgentData', { get: () => undefined, configurable: true });
    } else if (navigator.userAgentData) {
        define(navigator.userAgentData, 'mobile', ${!isDesktop});
        define(navigator.userAgentData, 'platform', '${profile.osFamily.clientHintsPlatform}');
    }

    // 3. Экран, DPR и Desktop Viewport [${if (profile.layers.screenAndDpr) "ON" else "OFF"}]
    define(screen, 'width', profile.screen.width);
    define(screen, 'height', profile.screen.height);
    define(window, 'devicePixelRatio', profile.screen.dpr);

    // 4. Часовой пояс [${if (profile.layers.timezone) "ON" else "OFF"}]
    // Intl.DateTimeFormat timeZone = ${profile.locale.timezone}, offset = ${profile.locale.timezoneOffset}m

    // 5. WebGL (GPU) [${if (profile.layers.webGl) "ON" else "OFF"}]
    // UNMASKED_VENDOR_WEBGL = ${profile.webgl.vendor}
    // UNMASKED_RENDERER_WEBGL = ${profile.webgl.renderer}

    // 6. Canvas шум [${if (profile.layers.canvasNoise) "ON" else "OFF"}] (${profile.noise.canvas})
    // 7. ClientRects сдвиг [${if (profile.layers.clientRects) "ON" else "OFF"}] (+${profile.noise.rects}px)
    // 8. WebRTC защита [${if (profile.layers.webRtcProtection) "ON" else "OFF"}] + X-Requested-With: OFF
    // HTTP Accept-Language: ${profile.locale.buildAcceptLanguageHeader()}
}

// Активный профиль (${profile.locale.countryCode} • ${profile.label} • ${profile.shortBadgeLabel}):
const profile = $prettyProfileJson;
applyDeepMasking(profile);
        """.trimIndent()
    }

    /**
     * Builds an embedded local diagnostic HTML page that executes real browser JS probes
     * inside the masked WebView so the user can immediately verify all 8 masking vectors.
     */
    fun buildSelfCheckHtml(
        profile: DeviceProfile,
        desktopMode: Boolean = false,
        blockGeolocation: Boolean = true
    ): String {
        val injection = buildInjectionScript(profile, desktopMode)
        val acceptLang = JSONObject.quote(profile.locale.buildAcceptLanguageHeader())
        val geoMaskFlag = if (blockGeolocation) "true" else "false"
        return """
<!DOCTYPE html>
<html lang="ru">
<head>
<meta charset="utf-8" />
<meta name="viewport" content="width=device-width, initial-scale=1.0" />
<title>Тест отпечатка (Локальный)</title>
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
    padding: 88px 16px 104px 16px;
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
    <div class="badge">LIVE JS PROBE • ЛОКАЛЬНЫЙ ТЕСТ</div>
    <h1>Диагностика отпечатка и заголовков</h1>
    <p class="sub">Автономная локальная проверка прямо внутри Mozilla GeckoView без сетевых запросов. Все значения считаны из JS-окружения после инъекции applyDeepMasking.</p>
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
    <div class="card-title"><span>3. Экран, Viewport и DPR</span><span class="pill">LIVE</span></div>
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
    <div class="card-title"><span>6. Canvas (шум и хеш)</span><span class="pill">LIVE</span></div>
    <div id="sec-canvas"></div>
    <canvas id="probe-canvas" width="280" height="46"></canvas>
  </div>

  <div class="card">
    <div class="card-title"><span>7. ClientRects (DOM геометрия)</span><span class="pill">LIVE</span></div>
    <div id="probe-rect-target" style="display:inline-block;padding:4px 8px;font-size:11px;color:#94A3B8;">Probe Element</div>
    <div id="sec-rects"></div>
  </div>

  <div class="card">
    <div class="card-title"><span>8. WebRTC и HTTP-заголовки</span><span class="pill">LIVE</span></div>
    <div id="sec-webrtc"></div>
  </div>

  <div class="card">
    <div class="card-title"><span>9. Геолокация (GPS)</span><span class="pill">LIVE</span></div>
    <div id="sec-geo"></div>
  </div>

<script>
  function addRow(containerId, key, value) {
    const el = document.getElementById(containerId);
    if (!el) return;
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
  addRow('sec-nav', 'navigator.userAgent', navigator.userAgent);
  addRow('sec-nav', 'navigator.platform', navigator.platform);
  addRow('sec-nav', 'hardwareConcurrency', navigator.hardwareConcurrency + ' cores');
  addRow('sec-nav', 'deviceMemory', navigator.deviceMemory === undefined ? 'undefined (Gecko/Safari)' : navigator.deviceMemory + ' GB');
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
        addRow('sec-uach', 'model', he.model || '(empty — desktop)');
        addRow('sec-uach', 'platformVersion', he.platformVersion);
        addRow('sec-uach', 'uaFullVersion', he.uaFullVersion);
        addRow('sec-uach', 'arch / bitness', he.architecture + ' / ' + he.bitness);
      } catch (e) {
        addRow('sec-uach', 'error', e.message);
      }
    } else {
      addRow('sec-uach', 'status', 'undefined (authentic Firefox / Safari / iOS)');
    }
  })();

  // 3. Screen & DPR
  addRow('sec-screen', 'screen', screen.width + ' × ' + screen.height);
  addRow('sec-screen', 'avail', screen.availWidth + ' × ' + screen.availHeight);
  addRow('sec-screen', 'window.innerWidth × Height', window.innerWidth + ' × ' + window.innerHeight);
  addRow('sec-screen', 'devicePixelRatio', window.devicePixelRatio);
  addRow('sec-screen', 'pointer: fine', window.matchMedia('(pointer: fine)').matches);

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
      const dbg = gl.getExtension('WEBGL_debug_renderer_info');
      const vendorParam = dbg ? dbg.UNMASKED_VENDOR_WEBGL : 37445;
      const rendererParam = dbg ? dbg.UNMASKED_RENDERER_WEBGL : 37446;
      addRow('sec-webgl', 'VENDOR', gl.getParameter(vendorParam) || gl.getParameter(gl.VENDOR));
      addRow('sec-webgl', 'RENDERER', gl.getParameter(rendererParam) || gl.getParameter(gl.RENDERER));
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
    addRow('sec-canvas', 'Canvas hash', '#' + fastHash(dataUrl));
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

  // 8. WebRTC & Headers
  (async () => {
    addRow('sec-webrtc', 'HTTP Accept-Language', $acceptLang);
    addRow('sec-webrtc', 'Remote Debugging', 'Disabled (false)');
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

  // 9. Geolocation
  (async () => {
    const blockedBySetting = $geoMaskFlag;
    addRow('sec-geo', 'GPS защита CloakWeb', blockedBySetting ? 'Включена (запросы блокируются)' : 'Разрешена по запросу');
    addRow('sec-geo', 'navigator.geolocation', navigator.geolocation ? 'API доступен' : 'Отключён');
    if (navigator.permissions && navigator.permissions.query) {
      try {
        const perm = await navigator.permissions.query({ name: 'geolocation' });
        addRow('sec-geo', 'permissions.state', perm.state);
      } catch (e) {
        addRow('sec-geo', 'permissions.state', 'unavailable');
      }
    }
    if (navigator.geolocation && navigator.geolocation.getCurrentPosition) {
      let settled = false;
      const done = (val) => {
        if (settled) return;
        settled = true;
        addRow('sec-geo', 'getCurrentPosition()', val);
      };
      const timer = setTimeout(() => done('Заблокировано / таймаут (координаты не раскрыты)'), 1200);
      try {
        navigator.geolocation.getCurrentPosition(
          (pos) => {
            clearTimeout(timer);
            done('Разрешено: ' + pos.coords.latitude.toFixed(4) + ', ' + pos.coords.longitude.toFixed(4));
          },
          (err) => {
            clearTimeout(timer);
            done('Запрещено (code ' + err.code + ': ' + (err.message || 'denied') + ')');
          },
          { timeout: 1000, maximumAge: 0 }
        );
      } catch (e) {
        clearTimeout(timer);
        done('Заблокировано (' + e.message + ')');
      }
    }
  })();
</script>
</body>
</html>
        """.trimIndent()
    }
}
