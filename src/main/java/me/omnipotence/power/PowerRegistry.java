package me.omnipotence.power;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Every power in the plugin, by id. */
public final class PowerRegistry {

    private final Map<String, Power> powers = new LinkedHashMap<>();

    public void add(Power p) {
        if (powers.containsKey(p.id)) throw new IllegalStateException("Duplicate power id " + p.id);
        powers.put(p.id, p);
    }

    public void registerAll() {
        FormPowers.register(this);
        AbilityPowers.register(this);
        DestructionPowers.register(this);
        ElementPowers.register(this);
        TelekinesisPowers.register(this);
        MovementPowers.register(this);
        SummonPowers.register(this);
        WorldPowers.register(this);
        ControlPowers.register(this);
        DivinePowers.register(this);
        ArsenalPowers.register(this);
        MotionPowers.register(this);
        DominionPowers.register(this);
        CosmicPowers.register(this);
        NecroPowers.register(this);
        NaturePowers.register(this);
        ShadowPowers.register(this);
        ArcanePowers.register(this);
        ChaosPowers.register(this);
        WeaponPowers.register(this);
        ExpansionPowers.register(this);
    }

    public Power get(String id) {
        return id == null ? null : powers.get(id);
    }

    public Collection<Power> all() {
        return powers.values();
    }

    public List<Power> byCategory(Power.Category c) {
        List<Power> out = new ArrayList<>();
        for (Power p : powers.values()) if (c == null || p.category == c) out.add(p);
        return out;
    }
}
