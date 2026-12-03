package com.ll.data;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HardcorePricesTest {
static JsonObject json(String s) { return new Gson().fromJson(s, JsonObject.class); }

@Test
void prefersHighThenLow() {
    Map<Integer, Long> p = HardcorePrices.parse(json(
        "{\"data\":{\"4151\":{\"high\":2500000,\"low\":2400000},\"11832\":{\"high\":null,\"low\":9000000},"
            + "\"1\":{\"high\":null,\"low\":null}}}"));
    assertEquals(2_500_000L, p.get(4151));
    assertEquals(9_000_000L, p.get(11832));
    assertFalse(p.containsKey(1), "no trades = no price, so the bundled one stays");
}

@Test
void readsListAndUnwrappedLayouts() {
    assertEquals(5L, HardcorePrices.parse(json("{\"data\":[{\"id\":4151,\"high\":5,\"low\":4}]}")).get(4151));
    assertEquals(7L, HardcorePrices.parse(json("{\"4151\":{\"high\":null,\"low\":7}}")).get(4151));
}

@Test
void badBodyIsEmpty() {
    assertTrue(HardcorePrices.parse(null).isEmpty());
    assertTrue(HardcorePrices.parse(json("{\"error\":\"nope\"}")).isEmpty());
}

@Test
void livePriceReplacesBundledPrice() {
    DataService ds = new DataService();
    Gear whip = ds.loadGear().stream().filter(g -> g.id == 4151).findFirst().orElseThrow();
    Gear hc = ds.loadGear(Map.of(4151, 123L)).stream().filter(g -> g.id == 4151).findFirst().orElseThrow();
    assertNotEquals(123, whip.cost());
    assertEquals(123, hc.cost());
}
}
