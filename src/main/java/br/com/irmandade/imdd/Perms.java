package br.com.irmandade.imdd;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.permissions.Permission;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.PermissionLevel;

import java.util.function.Predicate;

/**
 * Checagem de OP (nível 2, "gamemaster") para comandos e para o resto do mod.
 *
 * No 26.4 o {@code .requires(...)} só aceita checks de permissão serializáveis (vanilla: PermissionProviderCheck).
 * Lambdas e {@code .and(...)} derrubam o carregamento do mundo, então condições de dinâmica NÃO ficam aqui:
 * ficam dentro do {@code executes} (ver {@code DynamicState.gate}).
 */
public final class Perms {
    private Perms() {}

    public static final Predicate<CommandSourceStack> OP =
            Commands.hasPermission(new PermissionCheck.Require(new Permission.HasCommandLevel(PermissionLevel.byId(2))));
}
