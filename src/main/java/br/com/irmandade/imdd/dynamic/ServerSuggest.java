package br.com.irmandade.imdd.dynamic;

import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.concurrent.CompletableFuture;

/**
 * 26.4: sugestões de comando precisam ser "serverOnly" (SuggestionProviders.serverOnly), senão o mundo não carrega.
 * Não consegui confirmar em qual pacote a classe SuggestionProviders ficou no 26.4 (o antigo,
 * net.minecraft.commands.synchronization, não existe mais), então ela é achada por nome, no mesmo estilo do ClientRegs.
 * Depois que o pacote for confirmado, dá para trocar por import direto e chamar SuggestionProviders.serverOnly(...).
 */
public final class ServerSuggest {
    private ServerSuggest() {}

    private static final String[] CANDIDATES = {
            "net.minecraft.commands.suggestions.SuggestionProviders",
            "net.minecraft.commands.synchronization.SuggestionProviders",
            "net.minecraft.commands.synchronization.suggestion.SuggestionProviders",
            "net.minecraft.commands.SuggestionProviders",
    };

    /** Sugestão que roda no servidor: recebe o servidor e o builder e devolve as sugestões. */
    @FunctionalInterface
    public interface Fn {
        CompletableFuture<Suggestions> suggest(MinecraftServer server, SuggestionsBuilder builder);
    }

    @SuppressWarnings("unchecked")
    public static SuggestionProvider<CommandSourceStack> serverOnly(Fn fn) {
        for (String name : CANDIDATES) {
            Class<?> holder;
            try {
                holder = Class.forName(name);
            } catch (ClassNotFoundException e) {
                continue;
            }
            for (Method m : holder.getMethods()) {
                if (!m.getName().equals("serverOnly") || m.getParameterCount() != 1) continue;
                Class<?> iface = m.getParameterTypes()[0];
                if (!iface.isInterface()) continue;
                InvocationHandler handler = (proxy, method, args) -> {
                    if (method.getDeclaringClass() == Object.class) {
                        return switch (method.getName()) {
                            case "hashCode" -> System.identityHashCode(proxy);
                            case "equals" -> proxy == args[0];
                            default -> "ServerSuggest";
                        };
                    }
                    if (method.isDefault()) return InvocationHandler.invokeDefault(proxy, method, args);
                    MinecraftServer server = null;
                    SuggestionsBuilder builder = null;
                    if (args != null) {
                        for (Object a : args) {
                            if (a instanceof MinecraftServer s) server = s;
                            else if (a instanceof SuggestionsBuilder b) builder = b;
                        }
                    }
                    return fn.suggest(server, builder);
                };
                try {
                    Object proxy = Proxy.newProxyInstance(iface.getClassLoader(), new Class<?>[]{iface}, handler);
                    return (SuggestionProvider<CommandSourceStack>) m.invoke(null, proxy);
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException("SuggestionProviders.serverOnly falhou em " + name, e);
                }
            }
        }
        throw new IllegalStateException("SuggestionProviders.serverOnly não achada (tentei " + String.join(", ", CANDIDATES) + ")");
    }
}
