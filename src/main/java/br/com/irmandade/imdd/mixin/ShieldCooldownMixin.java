package br.com.irmandade.imdd.mixin;

import br.com.irmandade.imdd.cs4.Cs4Abilities;
import br.com.irmandade.imdd.cs4.Cs4Relics;
import net.minecraft.world.item.ItemCooldowns;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Escudo Lendário: mostra o cooldown da rajada no item, e impede o escudo de bloquear enquanto estiver em cooldown. */
@Mixin(ItemCooldowns.class)
public abstract class ShieldCooldownMixin {

    /** O que é desenhado no item: o maior entre o cooldown do escudo (machado) e o da rajada. */
    @Inject(method = "getCooldownPercent", at = @At("RETURN"), cancellable = true)
    private void imdd$mostraRajada(ItemStack stack, float partialTick, CallbackInfoReturnable<Float> cir) {
        if (!Cs4Relics.is(stack, Cs4Relics.ESCUDO)) return;
        float rajada = ((ItemCooldowns) (Object) this).getCooldownPercent(Cs4Abilities.marcaDaRajada(), partialTick);
        cir.setReturnValue(Math.max(cir.getReturnValueF(), rajada));
    }

    /** Impede o uso (e o bloqueio) durante o cooldown da rajada, além do cooldown normal de escudo (machado). */
    @Inject(method = "isOnCooldown", at = @At("HEAD"), cancellable = true)
    private void imdd$bloqueiaNoCooldown(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (!Cs4Relics.is(stack, Cs4Relics.ESCUDO)) return;
        ItemCooldowns self = (ItemCooldowns) (Object) this;
        boolean rajada = self.getCooldownPercent(Cs4Abilities.marcaDaRajada(), 0.0f) > 0.0f;
        boolean escudo = self.getCooldownPercent(new ItemStack(Items.SHIELD), 0.0f) > 0.0f;
        cir.setReturnValue(rajada || escudo);
    }
}
