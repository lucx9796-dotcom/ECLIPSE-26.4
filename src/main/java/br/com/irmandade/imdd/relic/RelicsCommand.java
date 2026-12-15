package br.com.irmandade.imdd.relic;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

public final class RelicsCommand {
    private RelicsCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        // 26.4: o comando só existe nas dinâmicas com relíquias; os subcomandos são montados conforme a dinâmica atual.
        br.com.irmandade.imdd.dynamic.GatedCommands.add(dispatcher, "relics",
                () -> br.com.irmandade.imdd.dynamic.DynamicState.isImdd() || br.com.irmandade.imdd.dynamic.DynamicState.isCs4(),
                RelicsCommand::build);
    }

    private static LiteralArgumentBuilder<CommandSourceStack> build() {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("relics")
                // Só operadores (nível 2); a dinâmica (IMDD/CS4) é checada dentro de cada executes. Para liberar a todos, remova a linha abaixo.
                .requires(br.com.irmandade.imdd.dynamic.DynamicState.op())
                .executes(br.com.irmandade.imdd.dynamic.DynamicState.onlyRelics(ctx -> {
                    ServerPlayer who = ctx.getSource().getPlayerOrException();
                    // CS4: 18 slots, relíquias lendárias. Com IMDD + CS4 juntas, o /relics abre a da CS4; a do IMDD é /relics imdd
                    if (br.com.irmandade.imdd.dynamic.DynamicState.isCs4()) br.com.irmandade.imdd.cs4.Cs4Menu.open(who);
                    else RelicsMenu.open(who);
                    return 1;
                }));
        if (br.com.irmandade.imdd.dynamic.DynamicState.isImdd()) {
                root.then(Commands.literal("imdd")
                        .executes(br.com.irmandade.imdd.dynamic.DynamicState.onlyImdd(ctx -> { RelicsMenu.open(ctx.getSource().getPlayerOrException()); return 1; })));
                root.then(Commands.literal("entregues").executes(br.com.irmandade.imdd.dynamic.DynamicState.onlyImdd(ctx -> {
                    CommandSourceStack src = ctx.getSource();
                    for (String id : RelicRegistry.ids()) {
                        String owner = RelicDelivery.delivered().get(id);
                        String status;
                        if (owner != null) {
                            ServerPlayer online = src.getServer().getPlayerList().getPlayer(UUID.fromString(owner));
                            status = "entregue a " + (online != null ? online.getName().getString() : owner);
                        } else if (RelicDelivery.isReleased(id)) {
                            status = id.equals(StomperVault.ID) ? "liberada (pode sair nos cofres)" : "liberada";
                        } else if (RelicDelivery.EXCLUDED.contains(id)) {
                            status = "conquista especial (não é entregue)";
                        } else {
                            status = "livre";
                        }
                        String line = id + ": " + status;
                        src.sendSuccess(() -> Component.literal(line), false);
                    }
                    return 1;
                })));
                root.then(Commands.literal("sortear").executes(br.com.irmandade.imdd.dynamic.DynamicState.onlyImdd(ctx -> {
                    // novo sorteio para todos (útil na CS4, onde não há Dia do Expurgo para refazer o sorteio depois de relíquias destruídas)
                    br.com.irmandade.imdd.hardcore.RelicPurge.purgeAll(ctx.getSource().getServer());   // apaga as atuais (sem duplicar)
                    RelicDelivery.redrawAll(ctx.getSource().getServer(), br.com.irmandade.imdd.tab.TabText.parse("&dECS &7» &fAs relíquias foram &asorteadas de novo&f: todos receberam uma no baú do fim!"));
                    ctx.getSource().sendSuccess(() -> Component.literal("Novo sorteio feito: relíquias entregues no baú do fim (offline recebem ao entrar)."), true);
                    return 1;
                })));
                root.then(Commands.literal("liberar")
                        .then(Commands.argument("id", StringArgument.word()).executes(br.com.irmandade.imdd.dynamic.DynamicState.onlyImdd(ctx -> {
                            String id = StringArgument.getString(ctx, "id");
                            if (!RelicRegistry.ids().contains(id)) {
                                ctx.getSource().sendFailure(Component.literal("Relíquia '" + id + "' não existe. Use /relics entregues para ver os ids."));
                                return 0;
                            }
                            RelicDelivery.release(id);
                            String msg = id.equals(StomperVault.ID)
                                    ? "Relíquia 'stomper' liberada: aberturas de cofres zeradas; sai na 101ª abertura de cada jogador. A cópia antiga foi invalidada."
                                    : id.equals(WardenRelic.ID)
                                    ? "Relíquia 'warden' liberada: mortes de Warden zeradas; sai no 11º Warden de cada jogador. A cópia antiga foi invalidada."
                                    : "Relíquia '" + id + "' liberada.";
                            ctx.getSource().sendSuccess(() -> Component.literal(msg), true);
                            return 1;
                        }))));
        }
        if (br.com.irmandade.imdd.dynamic.DynamicState.isCs4()) {
                root.then(Commands.literal("cs4")
                        .executes(br.com.irmandade.imdd.dynamic.DynamicState.onlyCs4(ctx -> { br.com.irmandade.imdd.cs4.Cs4Menu.open(ctx.getSource().getPlayerOrException()); return 1; })));
        }
        return root;
    }
}