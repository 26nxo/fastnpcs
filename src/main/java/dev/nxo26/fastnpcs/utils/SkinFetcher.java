package dev.nxo26.fastnpcs.utils;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public final class SkinFetcher {

    private static final String PROFILE_URL = "https://api.mojang.com/users/profiles/minecraft/";
    private static final String SESSION_URL = "https://sessionserver.mojang.com/session/minecraft/profile/";

    private SkinFetcher() {
    }

    public static Skin fetch(String name) {
        try {
            String id = fetchId(name);
            if (id == null) {
                return null;
            }
            JsonObject response = getJson(SESSION_URL + id + "?unsigned=false");
            if (response == null) {
                return null;
            }
            JsonArray properties = response.getAsJsonArray("properties");
            if (properties == null || properties.size() == 0) {
                return null;
            }
            JsonObject texture = properties.get(0).getAsJsonObject();
            return new Skin(texture.get("value").getAsString(), texture.get("signature").getAsString());
        } catch (Exception exception) {
            return null;
        }
    }

    private static String fetchId(String name) throws Exception {
        JsonObject response = getJson(PROFILE_URL + name);
        return response == null ? null : response.get("id").getAsString();
    }

    private static JsonObject getJson(String url) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setConnectTimeout(5000);
        connection.setReadTimeout(5000);
        connection.setRequestProperty("User-Agent", "FastNPCS");
        if (connection.getResponseCode() != 200) {
            return null;
        }
        try (InputStreamReader reader = new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8)) {
            return new JsonParser().parse(reader).getAsJsonObject();
        }
    }
}
