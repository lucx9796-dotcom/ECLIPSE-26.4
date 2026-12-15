package br.com.irmandade.imdd.expurgo;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.Command;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.StringArgument;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.commands.synchronization.SuggestionProviders;

import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * /expurgo parar (ou encerrar): termina o Dia do Expurgo na hora.
 * /expurgo proibir: ninguém consegue ativar o Expurgo (queimar nether star não faz nada).
 * /expurgo extender on|off: com o Expurgo ativo, queimar outra nether star soma (on) ou não soma (off) +24h.
 * /expurgo enderchestblock on|off: on = baú do fim bloqueado durante o Expurgo (padrão); off = baú liberado.
 * /expurgo npcspawn on|off: on = nasce NPC quando alguém sai durante o Expurgo (padrão); off = não nasce.
 * /expurgo player list|add <jogador>|remove <jogador>: lista de quem já ativou o Expurgo (cada pessoa só ativa 1 vez).
 * /expurgo permitir: volta a poder ativar. /expurgo status: mostra se está proibido e se está ativo.
 */
public final class ExpurgoCommand {
    private ExpurgoCommand() {}

    // 26.4: .suggests não aceita lambda solta (crasha ao carregar o mundo); com dados do servidor usa-se SuggestionProviders.serverOnly.
    private static final SuggestionProvider<CommandSourceStack> ONLINE_NAMES = SuggestionProviders.serverOnly(
            (server, ctx, builder) -> suggest(
                    server.getPlayerList().getPlayers().stream().map(p -> p.getName().getString()).toList(), builder));
    private static final SuggestionProvider<CommandSourceStack> ACTIVATORS = SuggestionProviders.serverOnly(
            (server, ctx, builder) -> suggest(Expurgo.activators().values(), builder));

    private static CompletableFuture<Suggestions> suggest(Iterable<String> options, SuggestionsBuilder builder) {
        String typed = builder.getRemaining().toLowerCase(Locale.ROOT);
        for (String s : options) if (s.toLowerCase(Locale.ROOT).startsWith(typed)) builder.suggest(s);
        return builder.buildFuture();
    }

    /** literal <nome> [on|off]; sem argumento mostra o estado. */
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> toggle(
            String name, String label, java.util.function.BooleanSupplier get,
            java.util.function.Consumer<Boolean> set, String onMsg, String offMsg) {
        return Commands.literal(name)
                .executes(br.com.irmandade.imdd.dynamic.DynamicState.onlyImdd(ctx -> {
                    String msg = label + ": " + (get.getAsBoolean() ? "ON" : "OFF");
                    ctx.getSource().sendSuccess(() -> Component.literal(msg), false);
                    return 1;
                }))
                .then(Commands.literal("on").executes(br.com.irmandade.imdd.dynamic.DynamicState.onlyImdd(ctx -> {
                    set.accept(true);
                    ctx.getSource().sendSuccess(() -> Component.literal(onMsg), true);
                    return 1;
                })))
                .then(Commands.literal("off").executes(br.com.irmandade.imdd.dynamic.DynamicState.onlyImdd(ctx -> {
                    set.accept(false);
                    ctx.getSource().sendSuccess(() -> Component.literal(offMsg), true);
                    return 1;
                })));
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        Command<CommandSourceStack> stop = ctx -> {
            CommandSourceStack src = ctx.getSource();
            if (!Expurgo.isActive()) {
                src.sendFailure(Component.literal("O Dia do Expurgo não está ativo."));
                return 0;
            }
            Expurgo.end(src.getServer());
            src.sendSuccess(() -> Component.literal("Dia do Expurgo encerrado."), true);
            return 1;
        };
        br.com.irmandade.imdd.dynamic.GatedCommands.add(dispatcher, "expurgo", () -> br.com.irmandade.imdd.dynamic.DynamicState.isImdd(), () -> Commands.literal("expurgo")
                .requires(br.com.irmandade.imdd.dynamic.DynamicState.op())
                .then(Commands.literal("proibir").executes(br.com.irmandade.imdd.dynamic.DynamicState.onlyImdd(ctx -> {
                    Expurgo.setBlocked(true);
                    ctx.getSource().sendSuccess(() -> Component.literal("Dia do Expurgo proibido: ninguém consegue ativar. Se estiver ativo agora, use /expurgo parar."), true);
                    return 1;
                })))
                .then(Commands.literal("permitir").executes(br.com.irmandade.imdd.dynamic.DynamicState.onlyImdd(ctx -> {
                    Expurgo.setBlocked(false);
                    ctx.getSource().sendSuccess(() -> Component.literal("Dia do Expurgo permitido: queimar uma nether star volta a ativar."), true);
                    return 1;
                })))
                .then(Commands.literal("extender")
                        .executes(br.com.irmandade.imdd.dynamic.DynamicState.onlyImdd(ctx -> {
                            String msg = "Estender o Dia do Expurgo: " + (Expurgo.isExtendAllowed() ? "ON" : "OFF");
                            ctx.getSource().sendSuccess(() -> Component.literal(msg), false);
                            return 1;
                        }))
                        .then(Commands.literal("on").executes(br.com.irmandade.imdd.dynamic.DynamicState.onlyImdd(ctx -> {
                            Expurgo.setExtendAllowed(true);
                            ctx.getSource().sendSuccess(() -> Component.literal("Extender ON: queimar outra nether star com o Expurgo ativo soma +24h."), true);
                            return 1;
                        })))
                        .then(Commands.literal("off").executes(br.com.irmandade.imdd.dynamic.DynamicState.onlyImdd(ctx -> {
                            Expurgo.setExtendAllowed(false);
                            ctx.getSource().sendSuccess(() -> Component.literal("Extender OFF: com o Expurgo ativo, queimar outra nether star não soma tempo."), true);
                            return 1;
                        }))))
                .then(toggle("enderchestblock", "Bloqueio do baú do fim",
                        Expurgo::isEnderChestBlockEnabled, Expurgo::setEnderChestBlockEnabled,
                        "Bloqueio do baú do fim ON: o baú do fim fica bloqueado durante o Expurgo.",
                        "Bloqueio do baú do fim OFF: o baú do fim funciona durante o Expurgo."))
                .then(toggle("npcspawn", "Spawn de NPC",
                        Expurgo::isNpcSpawnEnabled, Expurgo::setNpcSpawnEnabled,
                        "Spawn de NPC ON: quem sair durante o Expurgo deixa um NPC.",
                        "Spawn de NPC OFF: quem sair durante o Expurgo não deixa NPC."))
                .then(Commands.literal("status").executes(br.com.irmandade.imdd.dynamic.DynamicState.onlyImdd(ctx -> {
                    String msg = "Ativação: " + (Expurgo.isBlocked() ? "PROIBIDA" : "permitida")
                            + " | Bloqueio do baú do fim: " + (Expurgo.isEnderChestBlockEnabled() ? "ON" : "OFF")
                            + " | Spawn de NPC: " + (Expurgo.isNpcSpawnEnabled() ? "ON" : "OFF")
                            + " | Estender: " + (Expurgo.isExtendAllowed() ? "ON" : "OFF")
                            + " | Dia do Expurgo: " + (Expurgo.isActive() ? "ativo" : "inativo");
                    ctx.getSource().sendSuccess(() -> Component.literal(msg), false);
                    return 1;
                })))
                .then(Commands.literal("player")
                        .then(Commands.literal("list").executes(br.com.irmandade.imdd.dynamic.DynamicState.onlyImdd(ctx -> {
                            var map = Expurgo.activators();
                            String msg = map.isEmpty() ? "Ninguém ativou o Dia do Expurgo ainda."
                                    : "Quem já ativou o Expurgo (" + map.size() + "): " + String.join(", ", map.values());
                            ctx.getSource().sendSuccess(() -> Component.literal(msg), false);
                            return map.size();
                        })))
                        .then(Commands.literal("add")
                                .then(Commands.argument("jogador", StringArgument.word())
                                        .suggests(ONLINE_NAMES)
                                        .executes(br.com.irmandade.imdd.dynamic.DynamicState.onlyImdd(ctx -> {
                                            String name = StringArgument.getString(ctx, "jogador");
                                            ServerPlayer p = ctx.getSource().getServer().getPlayerList().getPlayerByName(name);
                                            if (p == null) {
                                                ctx.getSource().sendFailure(Component.literal("O jogador precisa estar online para ser adicionado."));
                                                return 0;
                                            }
                                            if (Expurgo.hasActivated(p.getUUID())) {
                                                ctx.getSource().sendFailure(Component.literal(p.getName().getString() + " já está na lista."));
                                                return 0;
                                            }
                                            Expurgo.addActivator(p.getUUID(), p.getName().getString());
                                            ctx.getSource().sendSuccess(() -> Component.literal(p.getName().getString() + " não pode mais ativar o Dia do Expurgo."), true);
                                            return 1;
                                        }))))
                        .then(Commands.literal("remove")
                                .then(Commands.argument("jogador", StringArgument.word())
                                        .suggests(ACTIVATORS)
                                        .executes(br.com.irmandade.imdd.dynamic.DynamicState.onlyImdd(ctx -> {
                                            String name = StringArgument.getString(ctx, "jogador");
                                            if (!Expurgo.removeActivator(name)) {
                                                ctx.getSource().sendFailure(Component.literal(name + " não está na lista."));
                                                return 0;
                                            }
                                            ctx.getSource().sendSuccess(() -> Component.literal(name + " pode ativar o Dia do Expurgo de novo."), true);
                                            return 1;
                                        })))))
                .then(Commands.literal("parar").executes(br.com.irmandade.imdd.dynamic.DynamicState.onlyImdd(stop)))
                .then(Commands.literal("encerrar").executes(br.com.irmandade.imdd.dynamic.DynamicState.onlyImdd(stop))));
    }
}
