package br.com.irmandade.imdd.client;

import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;

/**
 * 26.4: os mapas do cliente (special model renderers, entradas do F3, ...) viraram registros em BuiltInClientRegistries.
 * O pacote exato dessa classe não foi confirmado, então ela é achada por nome (mesmo estilo do TranslucentBlocks).
 * Depois que compilar, dá para trocar por import direto e chamar Registry.register(BuiltInClientRegistries.X, id, valor).
 */
final class ClientRegs {
    private static final String[] CANDIDATES = {
            "net.minecraft.client.core.registries.BuiltInClientRegistries",
            "net.minecraft.core.registries.BuiltInClientRegistries",
            "net.minecraft.client.registries.BuiltInClientRegistries",
            "net.minecraft.client.BuiltInClientRegistries",
    };

    private ClientRegs() {}

    /** Acha o registro BuiltInClientRegistries.{field} (ex.: "DEBUG_SCREEN_ENTRY"). */
    @SuppressWarnings("rawtypes")
    private static Registry registry(String field) {
        for (String name : CANDIDATES) {
            Class<?> holder;
            try {
                holder = Class.forName(name);
            } catch (ClassNotFoundException e) {
                continue;
            }
            try {
                return (Registry) holder.getField(field).get(null);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("BuiltInClientRegistries." + field + " não encontrado em " + name, e);
            }
        }
        throw new IllegalStateException("BuiltInClientRegistries não achada (tentei " + String.join(", ", CANDIDATES) + ")");
    }

    /** Registra {@code value} em BuiltInClientRegistries.{field} (ex.: "SPECIAL_MODEL_RENDERER_TYPE"). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static <T> T register(String field, Identifier id, T value) {
        return (T) Registry.register(registry(field), id, value);
    }

    /** ResourceKey de {@code id} no registro {field} (no 26.4 várias APIs pedem ResourceKey em vez de Identifier). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static <T> ResourceKey<T> key(String field, Identifier id) {
        return (ResourceKey<T>) ResourceKey.create(registry(field).key(), id);
    }
}
