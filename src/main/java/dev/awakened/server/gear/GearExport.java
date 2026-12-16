package dev.awakened.server.gear;

import com.google.gson.GsonBuilder;
import dev.awakened.server.Awakened;
import net.minecraft.core.registries.BuiltInRegistries;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Liste aller Teile fuer das Ressourcenpaket (nur mit -Dawakened.export=datei). */
final class GearExport {
    private GearExport() {}

    static void run() {
        String to = System.getProperty("awakened.export");
        if (to == null) return;
        List<Map<String, Object>> out = new ArrayList<>();
        for (GearDef d : GearDb.ITEMS.values()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", d.id);
            m.put("name", d.name);
            m.put("type", d.type.name());
            m.put("realm", d.realm == null ? "" : d.realm.name());
            m.put("min", d.min.name());
            m.put("set", d.set == null ? "" : d.set.id);
            m.put("setName", d.set == null ? "" : d.set.name);
            m.put("unique", d.unique());
            m.put("prunk", d.prunk);
            m.put("base", BuiltInRegistries.ITEM.getKey(d.base).getPath());
            m.put("model", d.model == null ? "" : d.model);
            m.put("dye", d.dye);
            m.put("flavor", d.flavor);
            m.put("passive", d.passive);
            m.put("active", d.activeName + ": " + d.active);
            out.add(m);
        }
        try {
            Files.writeString(Path.of(to), new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(out));
        } catch (Exception e) { Awakened.LOG.error("Export", e); }
    }
}
