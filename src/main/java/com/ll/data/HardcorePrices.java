package com.ll.data;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

// Live Grand Exchange prices for the Hardcore worlds, from the OSRS Wiki's
// real-time price feed (the same service as prices.runescape.wiki/osrs-hc).
// Fetched once, off the client thread, while the data tables load - never
// at query time. Any failure returns an empty map, so the plugin falls back
// to its bundled main-game prices instead of breaking.
@Slf4j
public final class HardcorePrices {
// The feed prices.runescape.wiki/osrs-hc itself reads.
static final String LATEST_URL = "https://prices.runescape.wiki/api/v2/osrs-hc/latest";

private HardcorePrices() { }

public static Map<Integer, Long> fetch(OkHttpClient http, Gson gson) {
    Request request = new Request.Builder().url(LATEST_URL).build();
    try (Response response = http.newCall(request).execute()) {
        if (!response.isSuccessful() || response.body() == null) {
            log.warn("Hardcore prices unavailable (HTTP {}), using main-game prices", response.code());
            return Map.of();
        }
        Map<Integer, Long> prices = parse(gson.fromJson(response.body().charStream(), JsonElement.class));
        log.info("Loaded {} Hardcore world prices", prices.size());
        return prices;
    } catch (IOException | RuntimeException ex) {
        log.warn("Hardcore prices unavailable, using main-game prices", ex);
        return Map.of();
    }
}

// Item id -> the latest instant-buy price, else the latest instant-sell
// price - the same pick the bundled data makes (scripts/refresh_data.py).
// Reads the v1 layout {"data": {"<id>": {"high", "low"}}}, the same map
// without the "data" wrapper, and a list of rows that carry their own "id".
static Map<Integer, Long> parse(JsonElement body) {
    Map<Integer, Long> prices = new HashMap<>();
    if (body == null || body.isJsonNull()) return prices;
    JsonElement data = body.isJsonObject() && body.getAsJsonObject().has("data")
        ? body.getAsJsonObject().get("data") : body;
    if (data.isJsonArray()) {
        for (JsonElement row : data.getAsJsonArray()) {
            if (row.isJsonObject()) put(prices, number(row.getAsJsonObject(), "id"), row.getAsJsonObject());
        }
    } else if (data.isJsonObject()) {
        for (Map.Entry<String, JsonElement> entry : data.getAsJsonObject().entrySet()) {
            if (!entry.getValue().isJsonObject()) continue;
            try {
                put(prices, Long.parseLong(entry.getKey()), entry.getValue().getAsJsonObject());
            } catch (NumberFormatException ignored) {
                // not an item id
            }
        }
    }
    return prices;
}

static void put(Map<Integer, Long> prices, Long id, JsonObject row) {
    Long price = number(row, "high");
    if (price == null) price = number(row, "low");
    if (id != null && price != null && price > 0) prices.put(id.intValue(), price);
}

static Long number(JsonObject row, String key) {
    JsonElement value = row.get(key);
    if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) return null;
    return value.getAsLong();
}
}
