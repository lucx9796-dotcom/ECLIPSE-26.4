package br.com.irmandade.imdd.cs4;

import br.com.irmandade.imdd.Imdd;
import br.com.irmandade.imdd.mixin.PlayerProfileAccessor;
import br.com.irmandade.imdd.vanish.VanishState;
import com.mojang.authlib.GameProfile;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Disfarce do Relógio Lendário: troca o GameProfile do jogador (nome + skin) e mantém o UUID, então inventário,
 * permissões e dados salvos continuam dele. Nome no tab, chat, /tell, sugestões e painel de report seguem o perfil.
 * No cliente, PlayerInfoMixin e PlayerNameMixin atualizam a skin e o nick acima da cabeça.
 */
public final class Cs4Disguise {
    private static final Map<UUID, GameProfile> ORIGINAL = new HashMap<>();   // só quem está disfarçado

    private Cs4Disguise() {}

    /** Perfil verdadeiro (mesmo que o jogador esteja disfarçado). */
    public static GameProfile originalOf(ServerPlayer p) {
        return ORIGINAL.getOrDefault(p.getUUID(), p.getGameProfile());
    }

    public static boolean isDisguised(ServerPlayer p) { return ORIGINAL.containsKey(p.getUUID()); }

    public static void disguise(ServerPlayer p, GameProfile target) {
        GameProfile real = originalOf(p);
        ORIGINAL.put(p.getUUID(), real);
        apply(p, new GameProfile(p.getUUID(), target.name(), target.properties()));
        Imdd.LOGGER.info("Relógio Lendário: {} agora aparece como {}", real.name(), target.name());
    }

    public static void reveal(ServerPlayer p) {
        GameProfile real = ORIGINAL.remove(p.getUUID());
        if (real == null) return;
        apply(p, real);
        Imdd.LOGGER.info("Relógio Lendário: {} voltou ao normal", real.name());
    }

    /** Ao sair do servidor: devolve o perfil sem mandar pacotes (o disfarce não sobrevive à reconexão). */
    static void forget(ServerPlayer p) {
        GameProfile real = ORIGINAL.remove(p.getUUID());
        if (real != null) ((PlayerProfileAccessor) p).imdd$setGameProfile(real);
    }

    static void revealAll(MinecraftServer server) {
        if (ORIGINAL.isEmpty()) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) reveal(p);
    }

    private static void apply(ServerPlayer p, GameProfile profile) {
        ((PlayerProfileAccessor) p).imdd$setGameProfile(profile);
        MinecraftServer server = ((ServerLevel) p.level()).getServer();
        PlayerList list = server.getPlayerList();
        list.broadcastAll(new ClientboundPlayerInfoRemovePacket(List.of(p.getUUID())));
        list.broadcastAll(ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(p)));
        if (VanishState.isVanished(p.getUUID())) VanishState.refresh(server, true);
    }
}
