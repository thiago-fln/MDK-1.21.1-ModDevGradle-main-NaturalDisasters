package com.naturaldisasters.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.naturaldisasters.gametest.GameTestRegistration;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.server.Main;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Optional;

/**
 * Development only: with {@code -Dnaturaldisasters.gametest=true} the dedicated server starts the vanilla game test
 * server instead, runs every test and exits (Fabric API no longer ships a game test runner).
 */
@Mixin(Main.class)
public abstract class ServerMainMixin {
    @ModifyExpressionValue(method = "main", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/Eula;hasAgreedToEULA()Z"))
    private static boolean naturaldisasters$eula(boolean agreed) {
        return agreed || GameTestRegistration.ENABLED;
    }

    @Inject(method = "main", cancellable = true, at = @At(value = "INVOKE_ASSIGN",
            target = "Lnet/minecraft/server/packs/repository/ServerPacksSource;createPackRepository(Lnet/minecraft/world/level/storage/LevelStorageSource$LevelStorageAccess;)Lnet/minecraft/server/packs/repository/PackRepository;"))
    private static void naturaldisasters$gameTests(String[] args, CallbackInfo ci, @Local LevelStorageSource.LevelStorageAccess access,
                                                   @Local PackRepository packs) {
        if (!GameTestRegistration.ENABLED) return;
        Optional<String> filter = Optional.ofNullable(System.getProperty("naturaldisasters.gametest.filter"));
        MinecraftServer.spin(thread -> GameTestServer.create(thread, access, packs, filter, false, 1));
        ci.cancel();
    }
}
