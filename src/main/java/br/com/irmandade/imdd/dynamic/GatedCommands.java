package br.com.irmandade.imdd.dynamic;

import br.com.irmandade.imdd.Imdd;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.tree.CommandNode;
import net.minecraft.commands.CommandSourceStack;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * Comandos que só EXISTEM numa dinâmica (somem do tab nas outras).
 *
 * No 26.4 o .requires(...) não aceita mais condição própria (lambda), então em vez de esconder o comando com um
 * requires, ele é registrado/removido do dispatcher quando a dinâmica muda (refresh). O DynamicState.switchTo chama
 * refresh e depois reenvia a árvore de comandos para os jogadores (sendCommands).
 *
 * O builder é um Supplier para a árvore poder ser remontada com subcomandos diferentes conforme a dinâmica (ex.: /relics).
 */
public final class GatedCommands {
    private GatedCommands() {}

    private record Entry(String name, BooleanSupplier visible, Supplier<LiteralArgumentBuilder<CommandSourceStack>> builder) {}

    private static final List<Entry> ENTRIES = new ArrayList<>();
    private static CommandDispatcher<CommandSourceStack> dispatcher;

    /** Registra o comando se a dinâmica atual o permite; senão ele fica de fora até o refresh. */
    public static void add(CommandDispatcher<CommandSourceStack> d, String name, BooleanSupplier visible,
                           Supplier<LiteralArgumentBuilder<CommandSourceStack>> builder) {
        if (d != dispatcher) {   // dispatcher novo (início do servidor ou /reload): recomeça a lista
            dispatcher = d;
            ENTRIES.clear();
        }
        Entry e = new Entry(name, visible, builder);
        ENTRIES.add(e);
        apply(e);
    }

    /** Remonta todos conforme a dinâmica atual. Chamar quando a dinâmica mudar ou for carregada. */
    public static void refresh() {
        if (dispatcher == null) return;
        for (Entry e : ENTRIES) apply(e);
    }

    private static void apply(Entry e) {
        remove(e.name());
        if (e.visible().getAsBoolean()) dispatcher.register(e.builder().get());
    }

    /** Brigadier não tem remoção pública de nó: tira das três mapas internas do CommandNode. */
    @SuppressWarnings("unchecked")
    private static void remove(String name) {
        CommandNode<CommandSourceStack> root = dispatcher.getRoot();
        if (root.getChild(name) == null) return;
        try {
            for (String field : new String[]{"children", "literals", "arguments"}) {
                Field f = CommandNode.class.getDeclaredField(field);
                f.setAccessible(true);
                ((Map<String, ?>) f.get(root)).remove(name);
            }
        } catch (ReflectiveOperationException | RuntimeException ex) {
            Imdd.LOGGER.error("Não consegui remover o comando /{} do dispatcher", name, ex);
        }
    }
}
