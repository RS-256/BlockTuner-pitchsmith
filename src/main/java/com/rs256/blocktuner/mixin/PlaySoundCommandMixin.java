package com.rs256.blocktuner.mixin;

//? if <26.4 {
/*import com.mojang.brigadier.arguments.FloatArgumentType;
*///?} else {
import com.mojang.brigadier.arguments.ArgumentType;
import net.minecraft.commands.arguments.FloatArgument;
//?}
import net.minecraft.server.commands.PlaySoundCommand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(PlaySoundCommand.class)
public class PlaySoundCommandMixin {

    //? if <26.4 {
    /*@Redirect(
        method = "source",
        at = @At(
            value = "INVOKE",
            target = "Lcom/mojang/brigadier/arguments/FloatArgumentType;floatArg(FF)Lcom/mojang/brigadier/arguments/FloatArgumentType;",
            ordinal = 0,
            remap = false
        )
    )
    private static FloatArgumentType source(float min, float max) {
        return FloatArgumentType.floatArg(0);
    }
    *///?} else {
    // Since 26.4, PlaySoundCommand uses the minecraft wrapper FloatArgument instead of mojang original
    @Redirect(
        method = "source",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/commands/arguments/FloatArgument;floatArg(FF)Lcom/mojang/brigadier/arguments/ArgumentType;",
            ordinal = 0
        )
    )
    private static ArgumentType<Float> source(float min, float max) {
        return FloatArgument.floatArg(0);
    }
    //?}
}
