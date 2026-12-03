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
// Same shape as /api/v1/osrs/latest: {"data": {"<id>": {"high": n, "low": n, ...}}}.
static final String LATEST_URL = "https://prices.runescape.wiki/api/v1/osrs-hc/latest";

private HardcorePrices() { }

public static Map<Integer, Long> fetch(OkHttpClient http, Gson gson) {
    Request request = new Request.Builder().url(LATEST_URL).build();
    try (Response response = http.newCall(request).execute()) {
        if (!response.isSuccessful() || response.body() == null) {
            log.warn("Hardcore prices unavailable (HTTP {}), using main-game prices", response.code());
            return Map.of();
        }
        Map<Integer, Long> prices = parse(gson.fromJson(response.body().charStream(), JsonObject.class));
        log.info("Loaded {} Hardcore world prices", prices.size());
        return prices;
    } catch (IOException | RuntimeException ex) {
        log.warn("Hardcore prices unavailable, using main-game prices", ex);
        return Map.of();
    }
}

// Item id -> the latest instant-buy price, else the latest instant-sell
// price - the same pick the bundled data makes (scripts/refresh_data.py).
static Map<Integer, Long> parse(JsonObject body) {
    Map<Integer, Long> prices = new HashMap<>();
    JsonObject data = body == null ? null : body.getAsJsonObject("data");
    if (data == null) return prices;
    for (Map.Entry<String, JsonElement> entry : data.entrySet()) {
        if (!entry.getValue().isJsonObject()) continue;
        JsonObject row = entry.getValue().getAsJsonObject();
        Long price = number(row, "high");
        if (price == null) price = number(row, "low");
        try {
            if (price != null && price > 0) prices.put(Integer.parseInt(entry.getKey()), price);
        } catch (NumberFormatException ignored) {
            // not an item id
        }
    }
    return prices;
}

static Long number(JsonObject row, String key) {
    JsonElement value = row.get(key);
    return value == null || value.isJsonNull() ? null : value.getAsLong();
}
}
