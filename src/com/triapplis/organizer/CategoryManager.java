package com.triapplis.organizer;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class CategoryManager {

    public static final String CAT_AI = "IA";
    public static final String CAT_COMMUNICATION = "Communication";
    public static final String CAT_SOCIAL = "Réseaux sociaux";
    public static final String CAT_FINANCE = "Banque & Finance";
    public static final String CAT_MEDIA = "Vidéo & Musique";
    public static final String CAT_PHOTO = "Photo & Galerie";
    public static final String CAT_SHOPPING = "Shopping & Livraison";
    public static final String CAT_TRANSPORT = "Transport & Cartes";
    public static final String CAT_WORK = "Travail & Bureautique";
    public static final String CAT_GAMES = "Jeux";
    public static final String CAT_NEWS = "Actualités & Lecture";
    public static final String CAT_HEALTH = "Santé & Sport";
    public static final String CAT_TOOLS = "Outils & Sécurité";
    public static final String CAT_OTHER = "Autres";

    public static final List<String> DEFAULT_CATEGORIES = Arrays.asList(
            CAT_AI,
            CAT_COMMUNICATION,
            CAT_SOCIAL,
            CAT_FINANCE,
            CAT_MEDIA,
            CAT_PHOTO,
            CAT_SHOPPING,
            CAT_TRANSPORT,
            CAT_WORK,
            CAT_GAMES,
            CAT_NEWS,
            CAT_HEALTH,
            CAT_TOOLS,
            CAT_OTHER
    );

    private static final String PREFS_NAME = "triapplis_prefs";
    private static final String KEY_OVERRIDES = "category_overrides_json";
    private static final String KEY_CUSTOM_CATS = "custom_categories_json";
    private static final String KEY_FAVORITES = "favorite_packages_json";

    private final SharedPreferences prefs;
    private final Map<String, String> manualOverrides = new HashMap<>();
    private final List<String> customCategories = new ArrayList<>();
    private final List<String> favoritePackages = new ArrayList<>();

    private static final Map<String, String> CATEGORY_EMOJI = new LinkedHashMap<>();
    private static final Map<String, Integer> CATEGORY_COLOR = new LinkedHashMap<>();

    static {
        CATEGORY_EMOJI.put(CAT_AI, "\u2728");
        CATEGORY_EMOJI.put(CAT_COMMUNICATION, "\uD83D\uDCAC");
        CATEGORY_EMOJI.put(CAT_SOCIAL, "\uD83C\uDF10");
        CATEGORY_EMOJI.put(CAT_FINANCE, "\uD83D\uDCB3");
        CATEGORY_EMOJI.put(CAT_MEDIA, "\uD83C\uDFAC");
        CATEGORY_EMOJI.put(CAT_PHOTO, "\uD83D\uDCF7");
        CATEGORY_EMOJI.put(CAT_SHOPPING, "\uD83D\uDECD\uFE0F");
        CATEGORY_EMOJI.put(CAT_TRANSPORT, "\uD83D\uDDFA\uFE0F");
        CATEGORY_EMOJI.put(CAT_WORK, "\uD83D\uDCBC");
        CATEGORY_EMOJI.put(CAT_GAMES, "\uD83C\uDFAE");
        CATEGORY_EMOJI.put(CAT_NEWS, "\uD83D\uDCF0");
        CATEGORY_EMOJI.put(CAT_HEALTH, "\u2764\uFE0F");
        CATEGORY_EMOJI.put(CAT_TOOLS, "\uD83D\uDEE0\uFE0F");
        CATEGORY_EMOJI.put(CAT_OTHER, "\uD83D\uDCE6");

        CATEGORY_COLOR.put(CAT_AI, 0xFFA855F7);
        CATEGORY_COLOR.put(CAT_COMMUNICATION, 0xFF22C55E);
        CATEGORY_COLOR.put(CAT_SOCIAL, 0xFFEC4899);
        CATEGORY_COLOR.put(CAT_FINANCE, 0xFFEAB308);
        CATEGORY_COLOR.put(CAT_MEDIA, 0xFFEF4444);
        CATEGORY_COLOR.put(CAT_PHOTO, 0xFFF97316);
        CATEGORY_COLOR.put(CAT_SHOPPING, 0xFF14B8A6);
        CATEGORY_COLOR.put(CAT_TRANSPORT, 0xFF06B6D4);
        CATEGORY_COLOR.put(CAT_WORK, 0xFF3B82F6);
        CATEGORY_COLOR.put(CAT_GAMES, 0xFF8B5CF6);
        CATEGORY_COLOR.put(CAT_NEWS, 0xFF6366F1);
        CATEGORY_COLOR.put(CAT_HEALTH, 0xFFF43F5E);
        CATEGORY_COLOR.put(CAT_TOOLS, 0xFF64748B);
        CATEGORY_COLOR.put(CAT_OTHER, 0xFF94A3B8);
    }

    public CategoryManager(Context context) {
        this.prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        loadState();
    }

    private void loadState() {
        manualOverrides.clear();
        customCategories.clear();
        favoritePackages.clear();

        String overridesRaw = prefs.getString(KEY_OVERRIDES, "{}");
        try {
            JSONObject obj = new JSONObject(overridesRaw);
            Iterator<String> keys = obj.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                manualOverrides.put(k, obj.optString(k));
            }
        } catch (JSONException ignored) {
        }

        String customRaw = prefs.getString(KEY_CUSTOM_CATS, "[]");
        try {
            JSONArray arr = new JSONArray(customRaw);
            for (int i = 0; i < arr.length(); i++) {
                String name = arr.optString(i).trim();
                if (!name.isEmpty() && !customCategories.contains(name) && !DEFAULT_CATEGORIES.contains(name)) {
                    customCategories.add(name);
                }
            }
        } catch (JSONException ignored) {
        }

        String favRaw = prefs.getString(KEY_FAVORITES, "[]");
        try {
            JSONArray arr = new JSONArray(favRaw);
            for (int i = 0; i < arr.length(); i++) {
                String pkg = arr.optString(i).trim();
                if (!pkg.isEmpty() && !favoritePackages.contains(pkg)) {
                    favoritePackages.add(pkg);
                }
            }
        } catch (JSONException ignored) {
        }
    }

    private void saveOverrides() {
        JSONObject obj = new JSONObject();
        for (Map.Entry<String, String> entry : manualOverrides.entrySet()) {
            try {
                obj.put(entry.getKey(), entry.getValue());
            } catch (JSONException ignored) {
            }
        }
        prefs.edit().putString(KEY_OVERRIDES, obj.toString()).apply();
    }

    private void saveCustomCategories() {
        JSONArray arr = new JSONArray();
        for (String c : customCategories) {
            arr.put(c);
        }
        prefs.edit().putString(KEY_CUSTOM_CATS, arr.toString()).apply();
    }

    private void saveFavorites() {
        JSONArray arr = new JSONArray();
        for (String p : favoritePackages) {
            arr.put(p);
        }
        prefs.edit().putString(KEY_FAVORITES, arr.toString()).apply();
    }

    public List<String> getAllCategories() {
        List<String> all = new ArrayList<>();
        all.addAll(customCategories);
        all.addAll(DEFAULT_CATEGORIES);
        return all;
    }

    public List<String> getCustomCategories() {
        return new ArrayList<>(customCategories);
    }

    public boolean addCustomCategory(String name) {
        if (name == null) return false;
        String clean = name.trim();
        if (clean.isEmpty()) return false;
        for (String existing : getAllCategories()) {
            if (existing.equalsIgnoreCase(clean)) {
                return false;
            }
        }
        customCategories.add(clean);
        saveCustomCategories();
        return true;
    }

    public void deleteCustomCategory(String name) {
        if (customCategories.remove(name)) {
            saveCustomCategories();
            List<String> toRemove = new ArrayList<>();
            for (Map.Entry<String, String> e : manualOverrides.entrySet()) {
                if (name.equals(e.getValue())) {
                    toRemove.add(e.getKey());
                }
            }
            for (String k : toRemove) {
                manualOverrides.remove(k);
            }
            saveOverrides();
        }
    }

    public void setManualCategory(String packageName, String category) {
        manualOverrides.put(packageName, category);
        saveOverrides();
    }

    public void resetManualOverrides() {
        manualOverrides.clear();
        saveOverrides();
    }

    public boolean isFavorite(String packageName) {
        return favoritePackages.contains(packageName);
    }

    public boolean toggleFavorite(String packageName) {
        if (favoritePackages.contains(packageName)) {
            favoritePackages.remove(packageName);
            saveFavorites();
            return false;
        } else {
            favoritePackages.add(packageName);
            saveFavorites();
            return true;
        }
    }

    public List<String> getFavoritePackages() {
        return new ArrayList<>(favoritePackages);
    }

    public static String getEmoji(String category) {
        String e = CATEGORY_EMOJI.get(category);
        return e != null ? e : "\uD83D\uDCC1";
    }

    public static int getAccentColor(String category) {
        Integer c = CATEGORY_COLOR.get(category);
        return c != null ? c : 0xFF3B82F6;
    }

    public String classify(String packageName, String label, int systemCategory) {
        String override = manualOverrides.get(packageName);
        if (override != null && getAllCategories().contains(override)) {
            return override;
        }

        String pkg = packageName == null ? "" : packageName.toLowerCase(Locale.ROOT);
        String name = normalize(label);

        // 1. IA (AI assistants & agents)
        if (matchesAny(pkg,
                "openai.chatgpt", "anthropic.claude", "deepseek", "google.android.apps.bard",
                "x.ai", "grok", "perplexity", "microsoft.copilot", "mistral", "poe.android",
                "character.ai", "antigravity", "pi.ai", "midjourney", "meta.ai",
                "manus", "huggingface", "ollama", "lmstudio", "coze", "you.com", "qwen", "kimi")
                || matchesExactWord(name, "chatgpt", "claude", "deepseek", "gemini", "grok",
                "antigravity", "perplexity", "copilot", "mistral", "poe", "qwen", "kimi", "manus")) {
            return CAT_AI;
        }

        // 2. Banque & Finance (Tunisia + international + crypto)
        if (matchesAny(pkg,
                "d17", "digipost", "poste.tn", "flouci", "kaoun", "bybit", "binance",
                "coinbase", "okx", "kraken", "kucoin", "bitget", "metamask", "trustwallet",
                "paypal", "wise", "revolut", "payoneer", "stripe", "tradingview",
                "biat", "mybiat", "attijari", "zitouna", "stb", "bna", "bhbank", "amenbank",
                "uib", "btk", "qnb", "sobflous", "konnect", "paymee", "edinar", "walletnfcrel",
                "google.android.apps.walletnfcrel", "samsung.android.spay", "boursorama",
                "creditagricole", "societegenerale", "n26", "monzo", "chase", "bank", "crypto", "wallet")
                || matchesExactWord(name, "d17", "flouci", "bybit", "binance", "paypal", "wise",
                "revolut", "biat", "mybiat", "zitouna", "attijari", "amen", "stb", "bna",
                "sobflous", "wallet", "portefeuille", "banque", "crypto", "trading")) {
            return CAT_FINANCE;
        }

        // 3. Communication (messaging, calls, email, meetings)
        if (matchesAny(pkg,
                "whatsapp", "facebook.orca", "facebook.mlite", "telegram", "viber",
                "tencent.mm", "wechat", "signal", "thoughtcrime.securesms", "truecaller",
                "android.dialer", "android.contacts", "android.mms", "google.android.apps.messaging",
                "google.android.gm", "microsoft.office.outlook", "yahoo.mobile.client.android.mail",
                "protonmail", "k9", "bluemail", "sparkmail", "google.android.apps.tachyon",
                "google.android.apps.meetings", "zoom.us", "microsoft.teams", "discord",
                "skype", "imo.android", "botim", "linecorp", "kakao", "slack")
                || matchesExactWord(name, "whatsapp", "messenger", "telegram", "viber", "wechat",
                "truecaller", "messages", "contacts", "telephone", "appel", "gmail", "mail",
                "email", "outlook", "meet", "zoom", "teams", "discord", "signal", "skype")) {
            return CAT_COMMUNICATION;
        }

        // 4. Réseaux sociaux
        if (matchesAny(pkg,
                "facebook.katana", "facebook.lite", "instagram", "zhiliaoapp.musically",
                "ss.android.ugc.trill", "tiktok", "snapchat", "linkedin", "twitter.android",
                "reddit", "threads", "barcelona", "pinterest", "ru.ok.android", "vkontakte",
                "tumblr", "mastodon", "bsky", "bluesky", "quora", "bereal")
                || matchesExactWord(name, "facebook", "instagram", "tiktok", "snapchat",
                "linkedin", "reddit", "threads", "pinterest", "twitter", "ok", "bluesky")) {
            return CAT_SOCIAL;
        }

        // 5. Vidéo & Musique
        if (matchesAny(pkg,
                "youtube", "google.android.videos", "netflix", "spotify", "soundcloud",
                "shazam", "videolan.vlc", "twitch", "instantbits.cast.webvideo", "webvideo",
                "amazon.avod", "disneyplus", "shahid", "osn", "deezer", "anghami",
                "miui.player", "miui.video", "music", "mxtech.videoplayer", "plex",
                "iptv", "smarters", "tivimate", "stremio", "kodi", "dailymotion",
                "crunchyroll", "molotov", "mycanal", "apple.android.music", "podcasts", "audible")
                || matchesExactWord(name, "youtube", "yt kids", "yt music", "google tv",
                "musique", "music", "shazam", "soundcloud", "twitch", "vlc", "netflix",
                "spotify", "deezer", "anghami", "shahid", "iptv", "video", "radio")) {
            return CAT_MEDIA;
        }

        // 6. Photo & Galerie
        if (matchesAny(pkg,
                "android.camera", "google.android.apps.photos", "miui.gallery", "sec.android.gallery",
                "gallery", "snapseed", "lightroom", "lemon.lvoverseas", "capcut", "inshot",
                "canva", "picsart", "vsco", "photoshop", "remini", "faceapp", "b612",
                "snowcorp", "photoroom", "kinemaster", "filmora", "vn.vlognow")
                || matchesExactWord(name, "appareil photo", "camera", "galerie", "gallery",
                "photos", "capcut", "inshot", "canva", "lightroom", "snapseed", "picsart")) {
            return CAT_PHOTO;
        }

        // 7. Shopping & Livraison (Tunisia + international + app stores)
        if (matchesAny(pkg,
                "carrefour", "jumia", "glovo", "yassir", "boltfood", "ubereats", "deliveroo",
                "temu", "aliexpress", "alibaba", "shein", "amazon.mShop", "ebay", "decathlon",
                "tayara", "monoprix", "aziza", "mg.tn", "mytek", "tunisianet", "founa",
                "xiaomi.mipicks", "getapps", "android.vending", "aptoide", "f-droid", "aurora",
                "vinted", "leboncoin", "ikea", "zara", "bershka", "lcwaikiki", "sephora")
                || matchesExactWord(name, "carrefour", "jumia", "glovo", "yassir", "temu",
                "aliexpress", "shein", "amazon", "decathlon", "tayara", "getapps",
                "play store", "boutique", "shop", "shopping", "livraison")) {
            return CAT_SHOPPING;
        }

        // 8. Transport & Cartes
        if (matchesAny(pkg,
                "google.android.apps.maps", "waze", "bolt", "indriver", "indrive", "uber",
                "careem", "heem", "heetch", "booking", "airbnb", "tripadvisor", "skyscanner",
                "flightradar", "tunisair", "nouvelair", "transavia", "airfrance", "ryanair",
                "sncft", "transtu", "moovit", "citymapper", "komoot", "osmand", "earth")
                || matchesExactWord(name, "maps", "cartes", "waze", "bolt", "indrive", "uber",
                "booking", "airbnb", "flightradar", "tunisair", "voyage", "taxi", "gps")) {
            return CAT_TRANSPORT;
        }

        // 9. Travail & Bureautique (docs, calendar, remote desktop, dev, cloud drive)
        if (matchesAny(pkg,
                "adobe.reader", "acrobat", "google.android.calendar", "miui.calendar", "calendar",
                "anydesk", "chromeremotedesktop", "teamviewer", "rustdesk", "parsec",
                "google.android.apps.docs", "docs.editors", "onedrive", "dropbox", "mega.privacy",
                "microsoft.office", "wps.moffice", "notion", "evernote", "google.android.keep",
                "miui.notes", "obsidian", "trello", "asana", "jira", "github", "gitlab",
                "termux", "vscode", "acode", "docusign", "camscanner", "adobe.scan",
                "google.android.apps.tasks", "todoist", "ticktick", "miui.scanner")
                || matchesExactWord(name, "adobe acrobat", "acrobat", "agenda", "calendrier",
                "calendar", "anydesk", "bureau a distance", "teamviewer", "drive", "docs",
                "sheets", "slides", "word", "excel", "powerpoint", "notes", "keep", "notion",
                "github", "termux", "pdf", "scanner", "trello", "onedrive", "dropbox")) {
            return CAT_WORK;
        }

        // 10. Jeux
        if (systemCategory == ApplicationInfo.CATEGORY_GAME
                || matchesAny(pkg,
                "applaydu", "gamecenter", "play.games", "xiaomi.glgm", "game", "supercell",
                "roblox", "minecraft", "mojang", "pubg", "tencent.ig", "dts.freefire",
                "activision", "ea.gp", "konami", "chess", "lichess", "king.candycrush",
                "dreamgames", "miniclip", "gameloft", "zynga", "niantic", "epicgames",
                "steam", "xbox", "playstation", "brawlstars", "clashroyale", "clashofclans")
                || matchesExactWord(name, "applaydu", "centre de jeux", "jeux", "game", "games",
                "chess", "echecs", "roblox", "minecraft", "pubg", "free fire", "fifa")) {
            return CAT_GAMES;
        }

        // 11. Actualités & Lecture
        if (systemCategory == ApplicationInfo.CATEGORY_NEWS
                || matchesAny(pkg,
                "google.android.apps.magazines", "flipboard", "medium", "kindle", "wattpad",
                "audible", "quran", "athan", "muslimpro", "duolingo", "coursera", "udemy",
                "khanacademy", "wikipedia", "bbc", "france24", "aljazeera", "mosaiquefm",
                "jawharafm", "shemsfm", "kapitalis", "businessnews", "lequipe", "sofascore",
                "flashscore", "365scores", "onefootball", "fotmob", "livescore")
                || matchesExactWord(name, "actualites", "news", "wikipedia", "duolingo",
                "quran", "coran", "sofascore", "flashscore", "365scores", "onefootball",
                "mosaique", "lecture", "kindle", "livres", "coursera", "udemy")) {
            return CAT_NEWS;
        }

        // 12. Santé & Sport
        if (matchesAny(pkg,
                "fitness", "health", "strava", "nike", "adidas", "garmin", "mi.health",
                "zepp", "huami", "huawei.health", "samsung.android.shealth", "myfitnesspal",
                "doctolib", "med.tn", "calm", "headspace", "flo.health", "steps", "workout")
                || matchesExactWord(name, "sante", "health", "fitness", "strava", "sport",
                "podometre", "zepp", "mi fitness", "workout", "medecin")) {
            return CAT_HEALTH;
        }

        // 13. Outils & Sécurité (browsers, authenticators, files, system tools, utilities)
        if (matchesAny(pkg,
                "android.chrome", "firefox", "brave", "opera", "microsoft.emmx", "duckduckgo",
                "samsung.android.app.sbrowser", "mi.globalbrowser", "kiwi", "torproject",
                "authenticator", "azure.authenticator", "google.android.apps.authenticator2",
                "authy", "bitwarden", "1password", "lastpass", "keepass", "dashlane",
                "password", "google.android.apps.nbu.files", "android.fileexplorer",
                "documentsui", "files", "calculator", "deskclock", "clock", "compass",
                "miui.compass", "miui.calculator", "miui.weather", "weather", "meteo",
                "android.settings", "securitycenter", "cleaner", "battery", "electron",
                "eshare", "downloader", "esaba.downloader", "google.android.googlequicksearchbox",
                "google.android.apps.subscriptions.red", "google.android.apps.cloudconsole",
                "google.android.apps.translate", "vpn", "wireguard", "openvpn", "protonvpn",
                "nordvpn", "cloudflare", "1dot1dot1dot1", "speedtest", "ookla", "wifi",
                "shareit", "miui.mishare", "mi.remote", "duokan.phone.remotecontroller",
                "recorder", "soundrecorder", "screenrecorder", "fmradio", "flashlight",
                "torch", "qrcode", "barcode", "ooredoo", "orange.tn", "tunisietelecom", "mytt")
                || matchesExactWord(name, "chrome", "firefox", "brave", "opera", "edge",
                "navigateur", "browser", "authenticator", "authentificateur", "mots de passe",
                "gestionnaire", "files", "fichiers", "calculatrice", "alarme", "horloge",
                "boussole", "parametres", "securite", "electron", "eshare", "downloader",
                "google", "google one", "google cloud", "traduction", "translate", "meteo",
                "vpn", "speedtest", "telecommande", "enregistreur", "ooredoo", "orange", "mytt")) {
            return CAT_TOOLS;
        }

        // 14. Android OS ApplicationInfo.category fallback (API 26+)
        switch (systemCategory) {
            case ApplicationInfo.CATEGORY_AUDIO:
            case ApplicationInfo.CATEGORY_VIDEO:
                return CAT_MEDIA;
            case ApplicationInfo.CATEGORY_IMAGE:
                return CAT_PHOTO;
            case ApplicationInfo.CATEGORY_SOCIAL:
                return CAT_SOCIAL;
            case ApplicationInfo.CATEGORY_MAPS:
                return CAT_TRANSPORT;
            case ApplicationInfo.CATEGORY_PRODUCTIVITY:
                return CAT_WORK;
            case ApplicationInfo.CATEGORY_ACCESSIBILITY:
                return CAT_TOOLS;
            default:
                return CAT_OTHER;
        }
    }

    private static boolean matchesAny(String haystack, String... needles) {
        for (String n : needles) {
            if (haystack.contains(n)) {
                return true;
            }
        }
        return false;
    }

    private static boolean matchesExactWord(String normalizedLabel, String... keywords) {
        if (normalizedLabel.isEmpty()) return false;
        for (String kw : keywords) {
            if (normalizedLabel.equals(kw)
                    || normalizedLabel.startsWith(kw + " ")
                    || normalizedLabel.endsWith(" " + kw)
                    || normalizedLabel.contains(" " + kw + " ")) {
                return true;
            }
        }
        return false;
    }

    public static String normalize(String input) {
        if (input == null) return "";
        String nfd = Normalizer.normalize(input, Normalizer.Form.NFD);
        String noAccents = nfd.replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        return noAccents.toLowerCase(Locale.ROOT).trim().replaceAll("\\s+", " ");
    }
}
