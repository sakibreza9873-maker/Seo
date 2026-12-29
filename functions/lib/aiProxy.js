"use strict";
var __createBinding = (this && this.__createBinding) || (Object.create ? (function(o, m, k, k2) {
    if (k2 === undefined) k2 = k;
    var desc = Object.getOwnPropertyDescriptor(m, k);
    if (!desc || ("get" in desc ? !m.__esModule : desc.writable || desc.configurable)) {
      desc = { enumerable: true, get: function() { return m[k]; } };
    }
    Object.defineProperty(o, k2, desc);
}) : (function(o, m, k, k2) {
    if (k2 === undefined) k2 = k;
    o[k2] = m[k];
}));
var __setModuleDefault = (this && this.__setModuleDefault) || (Object.create ? (function(o, v) {
    Object.defineProperty(o, "default", { enumerable: true, value: v });
}) : function(o, v) {
    o["default"] = v;
});
var __importStar = (this && this.__importStar) || (function () {
    var ownKeys = function(o) {
        ownKeys = Object.getOwnPropertyNames || function (o) {
            var ar = [];
            for (var k in o) if (Object.prototype.hasOwnProperty.call(o, k)) ar[ar.length] = k;
            return ar;
        };
        return ownKeys(o);
    };
    return function (mod) {
        if (mod && mod.__esModule) return mod;
        var result = {};
        if (mod != null) for (var k = ownKeys(mod), i = 0; i < k.length; i++) if (k[i] !== "default") __createBinding(result, mod, k[i]);
        __setModuleDefault(result, mod);
        return result;
    };
})();
Object.defineProperty(exports, "__esModule", { value: true });
exports.fetchTranscript = exports.generateAiContent = void 0;
const admin = __importStar(require("firebase-admin"));
const firestore_1 = require("firebase-admin/firestore");
const https_1 = require("firebase-functions/v2/https");
const DATABASE_ID = "ai-studio-android-minesafa-85ea945e-56c9-46a3-bfd1-309b1f02e108";
const REGION = "us-central1";
const SUPER_ADMIN_EMAILS = new Set([
    "meetfreeblog@gmail.com",
    "sakibreza9873@gmail.com",
]);
function getDb() {
    if (admin.apps.length === 0)
        admin.initializeApp();
    return (0, firestore_1.getFirestore)(admin.app(), DATABASE_ID);
}
function normalizeEmail(email) {
    return typeof email === "string" ? email.trim().toLowerCase() : "";
}
function isSafeDocId(id) {
    return typeof id === "string" && id.length >= 1 && id.length <= 128 && /^[a-zA-Z0-9_-]+$/.test(id);
}
async function verifyAdminCaller(request) {
    if (!request.auth) {
        throw new https_1.HttpsError("unauthenticated", "Admin authentication required.");
    }
    const uid = request.auth.uid;
    const tokenEmail = normalizeEmail(request.auth.token?.email);
    const emailVerified = request.auth.token?.email_verified === true;
    if (tokenEmail && emailVerified && SUPER_ADMIN_EMAILS.has(tokenEmail)) {
        return { uid, email: tokenEmail };
    }
    const adminDoc = await getDb().collection("admins").doc(uid).get();
    if (adminDoc.exists) {
        const role = String(adminDoc.get("role") || "");
        if (role === "super_admin" || role === "moderator") {
            return { uid, email: tokenEmail || String(adminDoc.get("email") || uid) };
        }
    }
    throw new https_1.HttpsError("permission-denied", "Caller is not authorized as a SKRIPZO administrator.");
}
function mapEngineToModuleSlug(rawId) {
    const clean = rawId.trim().toLowerCase();
    if (clean === "msr_seo")
        return "rankiq";
    if (clean === "msr_hook")
        return "hookiq";
    if (clean === "msr_shorts")
        return "cutiq";
    if (clean === "msr_verify")
        return "scaniq";
    return clean || "rankiq";
}
function isValidHttpsUrl(url) {
    const u = url.trim();
    return u.startsWith("https://") && u.length <= 500;
}
function isValidHttpOrHttpsUrl(url) {
    const u = url.trim();
    return (u.startsWith("https://") || u.startsWith("http://")) && u.length <= 500;
}
function extractFirstJsonObject(raw) {
    const trimmed = raw.trim();
    if (!trimmed)
        return null;
    // Strip optional markdown code fences
    const stripped = trimmed
        .replace(/^```(?:json)?\s*/i, "")
        .replace(/\s*```$/i, "")
        .trim();
    try {
        const parsed = JSON.parse(stripped);
        if (parsed && typeof parsed === "object" && !Array.isArray(parsed)) {
            return parsed;
        }
    }
    catch {
        // Try extracting substring from first { to last }
        const start = stripped.indexOf("{");
        const end = stripped.lastIndexOf("}");
        if (start >= 0 && end > start) {
            try {
                const sub = JSON.parse(stripped.slice(start, end + 1));
                if (sub && typeof sub === "object" && !Array.isArray(sub)) {
                    return sub;
                }
            }
            catch {
                return null;
            }
        }
    }
    return null;
}
async function callSingleAiProvider(params) {
    const t0 = Date.now();
    const cleanUrl = params.baseUrl.trim().replace(/\/+$/, "");
    const modelName = params.modelName.trim() || "gemini-2.5-flash";
    const isOpenAiModel = modelName.toLowerCase().startsWith("gpt-") ||
        modelName.toLowerCase().startsWith("o1") ||
        modelName.toLowerCase().startsWith("o3") ||
        modelName.toLowerCase().startsWith("o4") ||
        cleanUrl.includes("openai.com") ||
        cleanUrl.includes("/chat/completions") ||
        cleanUrl.includes("groq.com") ||
        cleanUrl.includes("openrouter.ai");
    const isGeminiEndpoint = !isOpenAiModel && (cleanUrl === "" ||
        cleanUrl.includes("generativelanguage.googleapis.com"));
    const ctrl = new AbortController();
    const timer = setTimeout(() => ctrl.abort(), 24000);
    try {
        if (isGeminiEndpoint) {
            const endpoint = cleanUrl && cleanUrl.includes(":generateContent")
                ? cleanUrl
                : `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(modelName)}:generateContent`;
            const generationConfig = {
                temperature: Math.min(1.5, Math.max(0, params.temperature)),
                maxOutputTokens: Math.min(65536, Math.max(64, params.maxTokens)),
            };
            if (params.wantJson && !params.useGoogleSearch) {
                generationConfig.responseMimeType = "application/json";
            }
            const body = {
                contents: [
                    {
                        role: "user",
                        parts: [{ text: params.userPrompt }],
                    },
                ],
                generationConfig,
            };
            if (params.systemPrompt.trim()) {
                body.systemInstruction = {
                    parts: [{ text: params.systemPrompt.trim() }],
                };
            }
            if (params.useGoogleSearch) {
                body.tools = [{ googleSearch: {} }];
            }
            const resp = await fetch(endpoint, {
                method: "POST",
                headers: {
                    "Content-Type": "application/json",
                    "x-goog-api-key": params.apiKey,
                },
                body: JSON.stringify(body),
                signal: ctrl.signal,
            });
            const latencyMs = Date.now() - t0;
            const rawText = await resp.text();
            let json = {};
            try {
                json = rawText ? JSON.parse(rawText) : {};
            }
            catch {
                json = {};
            }
            if (!resp.ok) {
                const errObj = (json.error && typeof json.error === "object")
                    ? json.error
                    : {};
                const errMsg = String(errObj.message || errObj.status || rawText.slice(0, 220) || `HTTP ${resp.status}`);
                return {
                    ok: false,
                    httpStatus: resp.status,
                    latencyMs,
                    activeModel: modelName,
                    provider: "Google Gemini",
                    text: "",
                    error: errMsg,
                };
            }
            const candidates = Array.isArray(json.candidates) ? json.candidates : [];
            const firstCand = (candidates[0] && typeof candidates[0] === "object")
                ? candidates[0]
                : {};
            const content = (firstCand.content && typeof firstCand.content === "object")
                ? firstCand.content
                : {};
            const parts = Array.isArray(content.parts) ? content.parts : [];
            const textOut = parts
                .map((p) => (p && typeof p === "object" ? String(p.text || "") : ""))
                .join("\n")
                .trim();
            if (!textOut) {
                return {
                    ok: false,
                    httpStatus: resp.status,
                    latencyMs,
                    activeModel: modelName,
                    provider: "Google Gemini",
                    text: "",
                    error: "Gemini returned an empty response.",
                };
            }
            return {
                ok: true,
                httpStatus: resp.status,
                latencyMs,
                activeModel: modelName,
                provider: "Google Gemini",
                text: textOut,
                error: "",
            };
        }
        // OpenAI-compatible or custom HTTPS endpoint
        const endpoint = cleanUrl
            ? (cleanUrl.endsWith("/chat/completions") || cleanUrl.includes("/api/ai/")
                ? cleanUrl
                : `${cleanUrl}/v1/chat/completions`)
            : "https://api.openai.com/v1/chat/completions";
        const isCustomProxy = endpoint.includes("/api/ai/");
        const reqBody = isCustomProxy
            ? {
                module_id: "skripzo_proxy",
                user_input: `${params.systemPrompt}\n\n${params.userPrompt}`.trim(),
                model_name: modelName,
                temperature: params.temperature,
                max_tokens: params.maxTokens,
            }
            : {
                model: modelName,
                messages: [
                    ...(params.systemPrompt.trim() ? [{ role: "system", content: params.systemPrompt.trim() }] : []),
                    { role: "user", content: params.userPrompt },
                ],
                temperature: Math.min(1.5, Math.max(0, params.temperature)),
                max_tokens: Math.min(16384, Math.max(64, params.maxTokens)),
                ...(params.wantJson ? { response_format: { type: "json_object" } } : {}),
            };
        const resp = await fetch(endpoint, {
            method: "POST",
            headers: {
                "Content-Type": "application/json",
                "Authorization": `Bearer ${params.apiKey}`,
                "x-api-key": params.apiKey,
            },
            body: JSON.stringify(reqBody),
            signal: ctrl.signal,
        });
        const latencyMs = Date.now() - t0;
        const rawText = await resp.text();
        let json = {};
        try {
            json = rawText ? JSON.parse(rawText) : {};
        }
        catch {
            json = {};
        }
        if (!resp.ok) {
            const errObj = (json.error && typeof json.error === "object")
                ? json.error
                : {};
            const errMsg = String(errObj.message || json.error || rawText.slice(0, 220) || `HTTP ${resp.status}`);
            return {
                ok: false,
                httpStatus: resp.status,
                latencyMs,
                activeModel: modelName,
                provider: isCustomProxy ? "Custom HTTPS Proxy" : "OpenAI-Compatible",
                text: "",
                error: errMsg,
            };
        }
        const choices = Array.isArray(json.choices) ? json.choices : [];
        const firstChoice = (choices[0] && typeof choices[0] === "object")
            ? choices[0]
            : {};
        const msg = (firstChoice.message && typeof firstChoice.message === "object")
            ? firstChoice.message
            : {};
        const textOut = String(msg.content || json.text || "").trim();
        if (!textOut) {
            return {
                ok: false,
                httpStatus: resp.status,
                latencyMs,
                activeModel: modelName,
                provider: isCustomProxy ? "Custom HTTPS Proxy" : "OpenAI-Compatible",
                text: "",
                error: "Provider returned an empty response.",
            };
        }
        return {
            ok: true,
            httpStatus: resp.status,
            latencyMs,
            activeModel: modelName,
            provider: isCustomProxy ? "Custom HTTPS Proxy" : "OpenAI-Compatible",
            text: textOut,
            error: "",
        };
    }
    catch (err) {
        const latencyMs = Date.now() - t0;
        const msg = err?.name === "AbortError"
            ? "Provider request timed out after 24s."
            : String(err?.message || "Network error");
        return {
            ok: false,
            httpStatus: 0,
            latencyMs,
            activeModel: modelName,
            provider: isGeminiEndpoint ? "Google Gemini" : "Custom Provider",
            text: "",
            error: msg,
        };
    }
    finally {
        clearTimeout(timer);
    }
}
// ============================================================================
// 1. SERVER-SIDE AI EXECUTION + MODEL FAILOVER + ADMIN KEY TESTER
// ============================================================================
exports.generateAiContent = (0, https_1.onCall)({ region: REGION, cors: true }, async (request) => {
    if (!request.auth) {
        throw new https_1.HttpsError("unauthenticated", "Authentication required.");
    }
    const uid = request.auth.uid;
    const payload = (request.data || {});
    const testMode = payload.testMode === true;
    const db = getDb();
    let isAdminCall = false;
    if (testMode) {
        await verifyAdminCaller(request);
        isAdminCall = true;
    }
    else {
        const userSnap = await db.collection("users").doc(uid).get();
        if (userSnap.exists) {
            const u = userSnap.data() || {};
            if (u.blocked === true || u.isBlocked === true) {
                throw new https_1.HttpsError("permission-denied", "Account is blocked.");
            }
        }
    }
    const rawModuleId = String(payload.moduleId || payload.engineId || "rankiq");
    const moduleId = mapEngineToModuleSlug(rawModuleId);
    const mode = String(payload.mode || "seo_bundle").trim().toLowerCase();
    const [logicSnap, vaultSnap, aiProvSnap] = await Promise.all([
        isSafeDocId(moduleId) ? db.collection("ai_models_logic").doc(moduleId).get() : Promise.resolve(null),
        db.collection("ai_admin_secrets").doc("config").get(),
        db.collection("admin_secrets").doc("ai_providers").get(),
    ]);
    const logic = (logicSnap && logicSnap.exists ? logicSnap.data() : {});
    const vault = (vaultSnap.exists ? vaultSnap.data() : {});
    const legacyProv = (aiProvSnap.exists ? aiProvSnap.data() : {});
    if (!testMode && logicSnap && logicSnap.exists) {
        if (logic.is_enabled === false) {
            return {
                ok: false,
                usedCloudAi: false,
                error: String(logic.disabled_reason || "This AI module is currently disabled by administrator."),
            };
        }
        const rolloutMode = String(logic.rollout_mode || "all_users").toLowerCase();
        if (rolloutMode === "off") {
            return { ok: false, usedCloudAi: false, error: "This AI module is currently turned off." };
        }
        if (rolloutMode === "selected_users") {
            const testers = Array.isArray(logic.target_test_uids) ? logic.target_test_uids.map(String) : [];
            if (!testers.includes(uid)) {
                return { ok: false, usedCloudAi: false, error: "This model is restricted to selected testers." };
            }
        }
        if (logic.requires_subscription === true) {
            const userSnap = await db.collection("users").doc(uid).get();
            const u = userSnap.data() || {};
            const expMs = Number(u.expiresAtMillis || 0);
            const activeSub = u.isSubscribed === true && (expMs === 0 || expMs > Date.now());
            if (!activeSub) {
                return { ok: false, usedCloudAi: false, error: "Active Pro subscription required for this AI model." };
            }
        }
    }
    const activeModel = (isAdminCall && typeof payload.overrideModelName === "string" && payload.overrideModelName.trim())
        ? payload.overrideModelName.trim()
        : String(logic.model_name || "gemini-2.5-flash").trim();
    const temperature = (isAdminCall && typeof payload.overrideTemperature === "number")
        ? payload.overrideTemperature
        : Number(logic.temperature ?? 0.7);
    const maxTokens = (isAdminCall && typeof payload.overrideMaxTokens === "number")
        ? payload.overrideMaxTokens
        : Number(logic.max_tokens ?? 2048);
    const baseUrlFromDoc = (isAdminCall && typeof payload.overrideApiBaseUrl === "string")
        ? payload.overrideApiBaseUrl.trim()
        : String(logic.api_base_url || vault.proxy_endpoint_url || "").trim();
    const useGoogleSearch = Boolean(logic.use_google_search);
    // Build ordered key + endpoint failover candidates
    const candidates = [];
    const pushCandidate = (label, keyRaw, urlRaw) => {
        const k = String(keyRaw || "").trim();
        if (!k)
            return;
        if (urlRaw && !isValidHttpsUrl(urlRaw))
            return;
        if (candidates.some((c) => c.apiKey === k && c.baseUrl === urlRaw))
            return;
        candidates.push({ label, apiKey: k, baseUrl: urlRaw });
    };
    if (isAdminCall && testMode) {
        const slot = String(payload.testVaultSlot || "").trim().toLowerCase();
        if (slot === "primary") {
            pushCandidate("Vault Primary", payload.overrideApiKey ?? vault.primary_api_key, baseUrlFromDoc);
        }
        else if (slot === "backup") {
            pushCandidate("Vault Backup", payload.overrideApiKey ?? vault.backup_api_key, baseUrlFromDoc);
        }
        else {
            pushCandidate("Module Key", payload.overrideApiKey ?? logic.api_key, baseUrlFromDoc);
            pushCandidate("Vault Primary", vault.primary_api_key, baseUrlFromDoc);
            pushCandidate("Vault Backup", vault.backup_api_key, baseUrlFromDoc);
            pushCandidate("Legacy AI Key", legacyProv.textApiKey, "");
        }
    }
    else {
        pushCandidate("Module Key", logic.api_key, baseUrlFromDoc);
        pushCandidate("Vault Primary", vault.primary_api_key, baseUrlFromDoc);
        pushCandidate("Vault Backup", vault.backup_api_key, baseUrlFromDoc);
        pushCandidate("Legacy AI Key", legacyProv.textApiKey, "");
    }
    if (candidates.length === 0) {
        if (testMode) {
            return {
                ok: false,
                httpStatus: 400,
                latencyMs: 0,
                activeModel,
                provider: "Unconfigured",
                preview: "",
                error: "No API key found in Module Key, Central AI Vault, or Legacy Provider Secrets.",
            };
        }
        return {
            ok: true,
            usedCloudAi: false,
            reason: "no_remote_key",
        };
    }
    const baseSystemPrompt = (isAdminCall && typeof payload.overridePrompt === "string" && payload.overridePrompt.trim())
        ? payload.overridePrompt.trim()
        : String(logic.system_prompt || "You are SKRIPZO AI Studio, an expert viral creator strategist for YouTube and Reels.");
    let systemPrompt = baseSystemPrompt;
    let userPrompt = String(payload.userInput || payload.script || "").trim().slice(0, 24000);
    let wantJson = false;
    if (testMode) {
        systemPrompt = "You are a health-check responder. Reply in one concise sentence confirming the model is active.";
        userPrompt = `Confirm connection for SKRIPZO module "${moduleId}" using ${activeModel}.`;
        wantJson = false;
    }
    else if (mode === "seo_bundle") {
        wantJson = true;
        const platform = String(payload.platform || "YouTube Long");
        const inputLang = String(payload.inputLanguage || "Auto-Detect");
        const outputLang = String(payload.outputLanguage || "English");
        const hashtagCount = Math.min(40, Math.max(3, Number(payload.hashtagCount || 15)));
        const includeTitle = payload.includeTitle !== false;
        const includeDescription = payload.includeDescription !== false;
        const includeHashtags = payload.includeHashtags !== false;
        const includeKeywords = payload.includeKeywords !== false;
        const includePoll = payload.includePoll !== false;
        const brandContext = String(payload.brandContext || "").trim().slice(0, 400);
        systemPrompt = `${baseSystemPrompt}\n\nRespond with a valid JSON object ONLY (no markdown outside JSON) matching this schema:\n{\n  "titles": string[] (5 viral click-worthy titles if requested),\n  "description": string (structured SEO description with CTA if requested),\n  "hashtags": string[] (${hashtagCount} relevant #hashtags if requested),\n  "keywords": string[] (18 high-intent search tags without # if requested),\n  "qualityScore": number (integer 70-99),\n  "syncBadgeNote": string (brief 1-line note),\n  "openingHooks": string[] (3 short attention hooks),\n  "shortsBeats": string[] (3 short-form pacing beats),\n  "communityPoll": { "question": string, "options": string[] }\n}`;
        userPrompt = [
            `Platform: ${platform}`,
            `Input Language: ${inputLang}`,
            `Output Language: ${outputLang}`,
            `Requested Sections: title=${includeTitle}, description=${includeDescription}, hashtags=${includeHashtags} (${hashtagCount}), keywords=${includeKeywords}, poll=${includePoll}`,
            brandContext ? `Brand/Channel Context: ${brandContext}` : "",
            `Creator Script / Topic:\n${userPrompt}`,
        ].filter(Boolean).join("\n");
    }
    else if (mode === "translate") {
        wantJson = true;
        const targetLanguage = String(payload.targetLanguage || payload.outputLanguage || "English");
        systemPrompt = `${baseSystemPrompt}\nTranslate and naturally adapt all creator metadata fields into ${targetLanguage}. Return valid JSON ONLY with keys: { "titles": string[], "description": string, "hashtags": string[], "keywords": string[], "syncBadgeNote": string }.`;
    }
    let lastAttempt = null;
    let usedCandidateLabel = candidates[0].label;
    for (const cand of candidates) {
        const res = await callSingleAiProvider({
            apiKey: cand.apiKey,
            baseUrl: cand.baseUrl,
            modelName: activeModel,
            systemPrompt,
            userPrompt,
            temperature: testMode ? 0.2 : temperature,
            maxTokens: testMode ? 128 : maxTokens,
            wantJson,
            useGoogleSearch: testMode ? false : useGoogleSearch,
        });
        lastAttempt = res;
        usedCandidateLabel = cand.label;
        if (res.ok)
            break;
    }
    if (!lastAttempt || !lastAttempt.ok) {
        if (testMode) {
            return {
                ok: false,
                httpStatus: lastAttempt?.httpStatus ?? 500,
                latencyMs: lastAttempt?.latencyMs ?? 0,
                activeModel: lastAttempt?.activeModel || activeModel,
                provider: lastAttempt?.provider || "Unknown",
                slotUsed: usedCandidateLabel,
                preview: "",
                error: lastAttempt?.error || "All configured API key candidates failed.",
            };
        }
        return {
            ok: false,
            usedCloudAi: false,
            httpStatus: lastAttempt?.httpStatus ?? 500,
            error: lastAttempt?.error || "AI service temporarily unavailable.",
        };
    }
    if (testMode) {
        return {
            ok: true,
            httpStatus: lastAttempt.httpStatus,
            latencyMs: lastAttempt.latencyMs,
            activeModel: lastAttempt.activeModel,
            provider: lastAttempt.provider,
            slotUsed: usedCandidateLabel,
            preview: lastAttempt.text.slice(0, 260),
            error: "",
        };
    }
    const parsedJson = wantJson ? extractFirstJsonObject(lastAttempt.text) : null;
    return {
        ok: true,
        usedCloudAi: true,
        moduleId,
        activeModel: lastAttempt.activeModel,
        provider: lastAttempt.provider,
        latencyMs: lastAttempt.latencyMs,
        text: lastAttempt.text,
        parsedJson,
    };
});
function parseTranscriptSlot(raw) {
    if (!raw || typeof raw !== "object") {
        return { endpointUrl: "", apiKey: "", enabled: false };
    }
    const m = raw;
    return {
        endpointUrl: String(m.endpointUrl || "").trim().replace(/\/+$/, ""),
        apiKey: String(m.apiKey || "").trim(),
        enabled: m.enabled === true,
    };
}
function mapLangCode(label) {
    const clean = label.trim().toLowerCase();
    if (clean.includes("hindi") && !clean.includes("hinglish"))
        return "hi";
    if (clean.includes("english"))
        return "en";
    return "auto";
}
async function callSingleTranscriptSlot(params) {
    const t0 = Date.now();
    const baseUrl = params.slot.endpointUrl;
    if (!isValidHttpOrHttpsUrl(baseUrl)) {
        return {
            ok: false,
            httpStatus: 400,
            latencyMs: 0,
            rawBody: "",
            error: `API ${params.slotNum} endpoint URL must start with http:// or https://`,
        };
    }
    const isSupadataStyle = baseUrl.toLowerCase().includes("supadata") ||
        baseUrl.toLowerCase().endsWith("/transcript");
    const ctrl = new AbortController();
    const timer = setTimeout(() => ctrl.abort(), 16000);
    try {
        const headers = { Accept: "application/json" };
        if (params.slot.apiKey) {
            headers["x-api-key"] = params.slot.apiKey;
            headers["Authorization"] = `Bearer ${params.slot.apiKey}`;
        }
        let resp;
        if (isSupadataStyle && !baseUrl.toLowerCase().includes("extract")) {
            const sep = baseUrl.includes("?") ? "&" : "?";
            const targetUrl = `${baseUrl}${sep}url=${encodeURIComponent(params.videoUrl)}` +
                (params.langCode !== "auto" ? `&lang=${encodeURIComponent(params.langCode)}` : "");
            resp = await fetch(targetUrl, {
                method: "GET",
                headers,
                redirect: "follow",
                signal: ctrl.signal,
            });
        }
        else {
            resp = await fetch(baseUrl, {
                method: "POST",
                headers: { ...headers, "Content-Type": "application/json" },
                body: JSON.stringify({ url: params.videoUrl, language: params.langCode }),
                redirect: "follow",
                signal: ctrl.signal,
            });
        }
        const latencyMs = Date.now() - t0;
        const rawBody = await resp.text();
        if (!resp.ok) {
            return {
                ok: false,
                httpStatus: resp.status,
                latencyMs,
                rawBody,
                error: `API ${params.slotNum} returned HTTP ${resp.status}: ${rawBody.slice(0, 180)}`,
            };
        }
        return {
            ok: true,
            httpStatus: resp.status,
            latencyMs,
            rawBody,
            error: "",
        };
    }
    catch (err) {
        const latencyMs = Date.now() - t0;
        const msg = err?.name === "AbortError"
            ? `API ${params.slotNum} timed out after 16s.`
            : String(err?.message || "Network error");
        return {
            ok: false,
            httpStatus: 0,
            latencyMs,
            rawBody: "",
            error: msg,
        };
    }
    finally {
        clearTimeout(timer);
    }
}
exports.fetchTranscript = (0, https_1.onCall)({ region: REGION, cors: true }, async (request) => {
    if (!request.auth) {
        throw new https_1.HttpsError("unauthenticated", "Authentication required.");
    }
    const uid = request.auth.uid;
    const payload = (request.data || {});
    const testMode = payload.testMode === true;
    const db = getDb();
    if (testMode) {
        await verifyAdminCaller(request);
    }
    else {
        const userSnap = await db.collection("users").doc(uid).get();
        if (userSnap.exists) {
            const u = userSnap.data() || {};
            if (u.blocked === true || u.isBlocked === true) {
                throw new https_1.HttpsError("permission-denied", "Account is blocked.");
            }
        }
    }
    const videoUrl = String(payload.videoUrl || "").trim();
    const preferredLanguage = String(payload.preferredLanguage || "Auto-Detect").trim();
    const langCode = mapLangCode(preferredLanguage);
    // Load saved secrets strictly via Admin SDK (fallback to legacy app_config/transcript_api during migration)
    const [secSnap, legacySnap] = await Promise.all([
        db.collection("admin_secrets").doc("transcript_api").get(),
        db.collection("app_config").doc("transcript_api").get(),
    ]);
    const secData = (secSnap.exists ? secSnap.data() : {});
    const legacyPayload = ((legacySnap.exists ? legacySnap.data()?.payload : null) || {});
    let primary = parseTranscriptSlot(secData.primary || legacyPayload.primary);
    let backup = parseTranscriptSlot(secData.backup || legacyPayload.backup);
    if (testMode) {
        const slotNum = Number(payload.testSlot) === 2 ? 2 : 1;
        const overrideUrl = String(payload.overrideUrl || "").trim().replace(/\/+$/, "");
        const overrideKey = String(payload.overrideKey || "").trim();
        const chosenSlot = slotNum === 2 ? backup : primary;
        const testSlotCfg = {
            endpointUrl: overrideUrl || chosenSlot.endpointUrl,
            apiKey: overrideKey || chosenSlot.apiKey,
            enabled: true,
        };
        if (!testSlotCfg.endpointUrl) {
            return {
                ok: false,
                slotUsed: slotNum,
                httpStatus: 400,
                latencyMs: 0,
                preview: "",
                error: `Enter an Endpoint URL for API ${slotNum} first.`,
            };
        }
        const sampleVideoUrl = videoUrl || "https://www.youtube.com/watch?v=dQw4w9WgXcQ";
        const res = await callSingleTranscriptSlot({
            slot: testSlotCfg,
            slotNum,
            videoUrl: sampleVideoUrl,
            langCode,
        });
        return {
            ok: res.ok,
            slotUsed: slotNum,
            httpStatus: res.httpStatus,
            latencyMs: res.latencyMs,
            preview: res.rawBody.slice(0, 220),
            error: res.error,
        };
    }
    if (!videoUrl || !isValidHttpOrHttpsUrl(videoUrl)) {
        throw new https_1.HttpsError("invalid-argument", "Valid videoUrl is required.");
    }
    if (primary.enabled && isValidHttpOrHttpsUrl(primary.endpointUrl)) {
        const r1 = await callSingleTranscriptSlot({ slot: primary, slotNum: 1, videoUrl, langCode });
        if (r1.ok && r1.rawBody.trim().length > 10) {
            return { ok: true, slotUsed: 1, rawBody: r1.rawBody, httpStatus: r1.httpStatus };
        }
    }
    if (backup.enabled && isValidHttpOrHttpsUrl(backup.endpointUrl)) {
        const r2 = await callSingleTranscriptSlot({ slot: backup, slotNum: 2, videoUrl, langCode });
        if (r2.ok && r2.rawBody.trim().length > 10) {
            return { ok: true, slotUsed: 2, rawBody: r2.rawBody, httpStatus: r2.httpStatus };
        }
    }
    return { ok: false, slotUsed: 0, rawBody: "", error: "No enabled transcript API succeeded." };
});
//# sourceMappingURL=aiProxy.js.map