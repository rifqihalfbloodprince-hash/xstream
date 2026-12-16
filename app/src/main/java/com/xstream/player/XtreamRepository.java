package com.xstream.player;

import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONException;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.Iterator;
import java.util.Locale;
import java.util.TimeZone;
import android.util.Base64;

/**
 * Xtream Codes data layer used by the unified XStream catalogue.
 * Keeps API parsing and URL construction out of the Activity/UI layer.
 */
public final class XtreamRepository {
    public enum Kind { LIVE, VOD, SERIES, EPISODE, CATCHUP }

    public static final class Account {
        public final String server;
        public final String username;
        public final String password;
        public final String vodType;

        public Account(String server, String username, String password, String vodType) {
            this.server = trimSlash(normalizeServer(server));
            this.username = username == null ? "" : username.trim();
            this.password = password == null ? "" : password;
            this.vodType = (vodType == null || vodType.trim().isEmpty()) ? "mkv" : vodType.trim();
        }

        public String apiUrl(String action) throws Exception {
            String base = server + "/player_api.php?username=" + enc(username)
                    + "&password=" + enc(password);
            return action == null || action.isEmpty() ? base : base + "&action=" + enc(action);
        }

        public String streamUrl(Kind kind, String id, String extension) throws Exception {
            String folder;
            switch (kind) {
                case VOD: folder = "movie"; break;
                case SERIES:
                case EPISODE: folder = "series"; break;
                default: folder = "live"; break;
            }
            String ext = extension == null || extension.trim().isEmpty()
                    ? (kind == Kind.VOD ? vodType : "ts") : extension.trim();
            return server + "/" + folder + "/" + encPath(username) + "/" + encPath(password)
                    + "/" + encPath(id) + "." + ext;
        }

        public String catchupUrl(String streamId, Date start, int durationMinutes, String extension)
                throws Exception {
            SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd:HH-mm", Locale.US);
            format.setTimeZone(TimeZone.getTimeZone("UTC"));
            String stamp = format.format(start);
            int duration = Math.max(1, durationMinutes);
            String ext = extension == null || extension.trim().isEmpty() ? "ts" : extension.trim();
            return server + "/timeshift/" + encPath(username) + "/" + encPath(password)
                    + "/" + duration + "/" + encPath(stamp) + "/" + encPath(streamId) + "." + ext;
        }
    }

    public static final class Item {
        public final Kind kind;
        public final String id;
        public final String name;
        public final String categoryId;
        public final String categoryName;
        public final String icon;
        public final String extension;
        public final String plot;
        public final String rating;
        public final String year;
        public final String streamUrl;
        public final boolean tvArchive;
        public final int tvArchiveDurationDays;

        Item(Kind kind, String id, String name, String categoryId, String categoryName,
             String icon, String extension, String plot, String rating, String year, String streamUrl,
             boolean tvArchive, int tvArchiveDurationDays) {
            this.kind = kind;
            this.id = id;
            this.name = name;
            this.categoryId = categoryId;
            this.categoryName = categoryName;
            this.icon = icon;
            this.extension = extension;
            this.plot = plot;
            this.rating = rating;
            this.year = year;
            this.streamUrl = streamUrl;
            this.tvArchive = tvArchive;
            this.tvArchiveDurationDays = Math.max(0, tvArchiveDurationDays);
        }
    }

    public static final class Program {
        public final String title;
        public final String description;
        public final long startTimestamp;
        public final long endTimestamp;

        Program(String title, String description, long startTimestamp, long endTimestamp) {
            this.title = title;
            this.description = description;
            this.startTimestamp = startTimestamp;
            this.endTimestamp = endTimestamp;
        }
    }

    private final Account account;

    public XtreamRepository(Account account) {
        if (account == null) throw new IllegalArgumentException("Account tidak boleh kosong.");
        this.account = account;
    }

    public Account getAccount() { return account; }

    public JSONObject authenticate() throws Exception {
        JSONObject response = getObject(account.apiUrl(""));
        JSONObject userInfo = response.optJSONObject("user_info");
        if (userInfo == null || userInfo.optInt("auth", 0) != 1) {
            throw new Exception("Login Xtream ditolak. Periksa server dan akun.");
        }
        return response;
    }

    public ArrayList<Item> getLive() throws Exception {
        return getStreams("get_live_categories", "get_live_streams", Kind.LIVE, "ts");
    }

    public ArrayList<Item> getVod() throws Exception {
        return getStreams("get_vod_categories", "get_vod_streams", Kind.VOD, account.vodType);
    }

    public ArrayList<Item> getSeries() throws Exception {
        JSONArray categories = getArray(account.apiUrl("get_series_categories"));
        java.util.HashMap<String, String> names = categoryMap(categories);
        JSONArray streams = getArray(account.apiUrl("get_series"));
        ArrayList<Item> result = new ArrayList<>();
        for (int i = 0; i < streams.length(); i++) {
            JSONObject row = streams.optJSONObject(i);
            if (row == null) continue;
            String id = row.optString("series_id", "");
            if (id.isEmpty()) continue;
            String categoryId = row.optString("category_id", "");
            result.add(new Item(Kind.SERIES, id,
                    row.optString("name", "Series " + (i + 1)), categoryId,
                    names.containsKey(categoryId) ? names.get(categoryId) : "Series",
                    row.optString("cover", row.optString("cover_big", "")), "",
                    row.optString("plot", ""), row.optString("rating", ""),
                    row.optString("releaseDate", ""), "", false, 0));
        }
        return result;
    }

    public ArrayList<Item> getSeriesEpisodes(String seriesId) throws Exception {
        JSONObject info = getObject(account.apiUrl("get_series_info") + "&series_id=" + enc(seriesId));
        JSONObject infoBlock = info.optJSONObject("info");
        String seriesName = infoBlock == null ? "Episode" : infoBlock.optString("name", "Episode");
        JSONObject episodes = info.optJSONObject("episodes");
        ArrayList<Item> result = new ArrayList<>();
        if (episodes == null) return result;
        ArrayList<String> seasons = new ArrayList<>();
        Iterator<String> seasonKeys = episodes.keys();
        while (seasonKeys.hasNext()) seasons.add(seasonKeys.next());
        Collections.sort(seasons, (left, right) -> {
            try { return Integer.compare(Integer.parseInt(left), Integer.parseInt(right)); }
            catch (NumberFormatException ignored) { return left.compareToIgnoreCase(right); }
        });
        for (String season : seasons) {
            JSONArray entries = episodes.optJSONArray(season);
            if (entries == null) continue;
            for (int i = 0; i < entries.length(); i++) {
                JSONObject episode = entries.optJSONObject(i);
                if (episode == null) continue;
                String id = episode.optString("id", "");
                if (id.isEmpty()) continue;
                String ext = episode.optString("container_extension", "mp4");
                String title = episode.optString("title", seriesName + " • S" + season + " E" + (i + 1));
                result.add(new Item(Kind.EPISODE, id, title, season, "Season " + season,
                        episode.optString("info", ""), ext,
                        episode.optString("plot", ""), episode.optString("rating", ""),
                        episode.optString("releasedate", ""),
                        account.streamUrl(Kind.EPISODE, id, ext), false, 0));
            }
        }
        return result;
    }

    public ArrayList<Program> getShortEpg(String streamId, int limit) throws Exception {
        int safeLimit = Math.max(1, Math.min(limit, 20));
        ArrayList<Program> result = new ArrayList<>();
        try {
            JSONArray rows = getArray(account.apiUrl("get_short_epg") + "&stream_id=" + enc(streamId)
                    + "&limit=" + safeLimit);
            result = parsePrograms(rows);
        } catch (Exception ignored) {
            // Continue with the provider's alternate EPG endpoint below.
        }
        if (!result.isEmpty()) return result;

        JSONObject table = getObject(account.apiUrl("get_simple_data_table")
                + "&stream_id=" + enc(streamId));
        JSONArray fallbackRows = table.optJSONArray("epg_listings");
        if (fallbackRows == null) fallbackRows = table.optJSONArray("data");
        return parsePrograms(fallbackRows);
    }

    private ArrayList<Program> parsePrograms(JSONArray rows) {
        ArrayList<Program> result = new ArrayList<>();
        if (rows == null) return result;
        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.optJSONObject(i);
            if (row == null) continue;
            String title = decodeEpgText(row.optString("title", "Program"));
            String description = decodeEpgText(row.optString("description", ""));
            long start = parseTimestamp(row, "start_timestamp", "start");
            long end = parseTimestamp(row, "stop_timestamp", "end");
            if (start <= 0) start = parseTimestamp(row, "start", "start_time");
            if (end <= 0) end = parseTimestamp(row, "end", "stop");
            if (title.trim().isEmpty()) title = "Program";
            result.add(new Program(title, description, start, end));
        }
        return result;
    }

    public JSONObject getVodInfo(String vodId) throws Exception {
        return getObject(account.apiUrl("get_vod_info") + "&vod_id=" + enc(vodId));
    }

    private ArrayList<Item> getStreams(String categoriesAction, String streamsAction,
                                       Kind kind, String fallbackExtension) throws Exception {
        java.util.HashMap<String, String> names = categoryMap(getArray(account.apiUrl(categoriesAction)));
        JSONArray streams = getArray(account.apiUrl(streamsAction));
        ArrayList<Item> result = new ArrayList<>();
        for (int i = 0; i < streams.length(); i++) {
            JSONObject row = streams.optJSONObject(i);
            if (row == null) continue;
            String id = row.optString(kind == Kind.VOD ? "stream_id" : "stream_id", "");
            if (id.isEmpty()) continue;
            String categoryId = row.optString("category_id", "");
            String ext = row.optString("container_extension", fallbackExtension);
            String name = row.optString("name", (kind == Kind.VOD ? "Film " : "Channel ") + (i + 1));
            result.add(new Item(kind, id, name, categoryId,
                    names.containsKey(categoryId) ? names.get(categoryId)
                            : (kind == Kind.VOD ? "Film" : "Live TV"),
                    row.optString(kind == Kind.VOD ? "stream_icon" : "stream_icon", ""),
                    ext, row.optString("plot", ""), row.optString("rating", ""),
                    row.optString("year", ""), account.streamUrl(kind, id, ext),
                    kind == Kind.LIVE && (row.optInt("tv_archive", 0) == 1
                            || "true".equalsIgnoreCase(row.optString("tv_archive", ""))),
                    kind == Kind.LIVE ? Math.max(0, row.optInt("tv_archive_duration", 0)) : 0));
        }
        return result;
    }

    private java.util.HashMap<String, String> categoryMap(JSONArray rows) {
        java.util.HashMap<String, String> names = new java.util.HashMap<>();
        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.optJSONObject(i);
            if (row != null) names.put(row.optString("category_id", ""),
                    row.optString("category_name", "Lainnya"));
        }
        return names;
    }

    private static JSONObject getObject(String address) throws Exception {
        return new JSONObject(request(address));
    }

    private static JSONArray getArray(String address) throws Exception {
        return new JSONArray(request(address));
    }

    private static String request(String address) throws Exception {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(address).openConnection();
            connection.setConnectTimeout(12000);
            connection.setReadTimeout(30000);
            connection.setInstanceFollowRedirects(true);
            connection.setRequestProperty("User-Agent", "XStream/1.0");
            int code = connection.getResponseCode();
            if (code < 200 || code >= 300) throw new Exception("Server mengembalikan HTTP " + code);
            try (InputStream input = connection.getInputStream();
                 BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
                StringBuilder body = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) body.append(line);
                return body.toString();
            }
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private static String decodeEpgText(String value) {
        if (value == null || value.trim().isEmpty()) return "";
        String raw = value.trim();
        // Xtream commonly Base64-encodes EPG title and description. Decode only
        // when the result looks like readable text; otherwise preserve the source.
        try {
            String compact = raw.replaceAll("\\s+", "");
            if (compact.length() >= 8 && compact.matches("[A-Za-z0-9+/]+={0,2}")) {
                byte[] bytes = Base64.decode(compact, Base64.DEFAULT);
                String decoded = new String(bytes, StandardCharsets.UTF_8).trim();
                if (!decoded.isEmpty() && decoded.chars().filter(c -> c >= 32 || c == 9 || c == 10 || c == 13).count()
                        >= decoded.length() * 0.9) return decoded;
            }
        } catch (Exception ignored) { }
        return raw;
    }

    private static long parseTimestamp(JSONObject row, String numericKey, String textKey) {
        Object value = row.opt(numericKey);
        if (value instanceof Number) return ((Number) value).longValue();

        String raw = value == null || JSONObject.NULL.equals(value)
                ? "" : String.valueOf(value).trim();
        if (raw.isEmpty()) raw = row.optString(textKey, "").trim();
        if (raw.isEmpty() || "null".equalsIgnoreCase(raw)) return 0L;

        // Xtream providers commonly return epoch seconds, epoch milliseconds,
        // or a formatted date in the start/end text fields.
        try { return Long.parseLong(raw); } catch (NumberFormatException ignored) { }

        // ISO-8601 offsets are common in newer provider responses.
        try {
            java.time.Instant instant = java.time.OffsetDateTime.parse(raw).toInstant();
            return instant.getEpochSecond();
        } catch (Exception ignored) { }
        try {
            return java.time.Instant.parse(raw).getEpochSecond();
        } catch (Exception ignored) { }

        String[] patterns = {
                "yyyy-MM-dd HH:mm:ss",
                "yyyy-MM-dd'T'HH:mm:ss",
                "yyyy-MM-dd'T'HH:mm:ss.SSS",
                "yyyy-MM-dd:HH-mm",
                "yyyy-MM-dd"
        };
        for (String pattern : patterns) {
            SimpleDateFormat parser = new SimpleDateFormat(pattern, Locale.US);
            parser.setLenient(false);
            parser.setTimeZone(TimeZone.getDefault());
            java.text.ParsePosition position = new java.text.ParsePosition(0);
            Date parsed = parser.parse(raw, position);
            if (parsed != null && position.getIndex() == raw.length()) {
                return parsed.getTime() / 1000L;
            }
        }

        // A trailing Z explicitly marks UTC; do not interpret it as device-local time.
        if (raw.endsWith("Z")) {
            SimpleDateFormat utcParser =
                    new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
            utcParser.setLenient(false);
            utcParser.setTimeZone(TimeZone.getTimeZone("UTC"));
            java.text.ParsePosition position = new java.text.ParsePosition(0);
            Date parsed = utcParser.parse(raw, position);
            if (parsed != null && position.getIndex() == raw.length()) {
                return parsed.getTime() / 1000L;
            }
        }
        return 0L;
    }

    private static String normalizeServer(String server) {
        String value = server == null ? "" : server.trim();
        if (!value.matches("(?i)^https?://.*")) value = "http://" + value;
        return value;
    }

    private static String trimSlash(String value) {
        while (value.endsWith("/")) value = value.substring(0, value.length() - 1);
        return value;
    }

    private static String enc(String value) throws Exception {
        return URLEncoder.encode(value == null ? "" : value, "UTF-8");
    }

    private static String encPath(String value) throws Exception {
        return enc(value).replace("+", "%20");
    }
}
