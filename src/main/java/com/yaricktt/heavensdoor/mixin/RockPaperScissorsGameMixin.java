package com.yaricktt.heavensdoor.mixin;

import com.github.standobyte.jojo.entity.mob.rps.RockPaperScissorsGame;
import com.github.standobyte.jojo.network.PacketManager;
import com.github.standobyte.jojo.network.packets.fromserver.ability_specific.RPSGameStatePacket;
import com.github.standobyte.jojo.power.IPower;
import com.github.standobyte.jojo.power.IPowerType;
import com.github.standobyte.jojo.power.impl.stand.IStandPower;
import com.google.common.collect.Maps;
import com.yaricktt.heavensdoor.init.InitStands;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.Util;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;

@Mixin(value = RockPaperScissorsGame.class, remap = false)
public abstract class RockPaperScissorsGameMixin {

    @Shadow
    private void sendPick(ServerWorld world, RockPaperScissorsGame.RockPaperScissorsPlayerData player, boolean toOpponent) {}

    @Inject(method = "initCheat", at = @At("TAIL"), remap = false)
    private static void addHeavensDoorCheat(CallbackInfo ci) {
        try {
            Field cheatsField = RockPaperScissorsGame.class.getDeclaredField("CHEATS");
            cheatsField.setAccessible(true);
            @SuppressWarnings("unchecked")
            Map<IPower.PowerClassification, Map<IPowerType<?, ?>, RockPaperScissorsGame.RPSCheat>> cheats =
                    (Map<IPower.PowerClassification, Map<IPowerType<?, ?>, RockPaperScissorsGame.RPSCheat>>) cheatsField.get(null);

            Map<IPowerType<?, ?>, RockPaperScissorsGame.RPSCheat> standCheats = cheats.get(IPower.PowerClassification.STAND);
            if (standCheats == null) {
                standCheats = Util.make(Maps.newHashMap(), m -> {});
                cheats.put(IPower.PowerClassification.STAND, standCheats);
            }

            standCheats.put(InitStands.HEAVENS_DOOR_STAND.getStandType(), (game, player, world) -> {
                if (world.isClientSide()) return;

                ServerWorld serverWorld = (ServerWorld) world;
                RockPaperScissorsGameMixin gameMixin = (RockPaperScissorsGameMixin) (Object) game;

                RockPaperScissorsGame.RockPaperScissorsPlayerData opponent = player == game.player1 ? game.player2 : game.player1;
                gameMixin.sendPick(serverWorld, opponent, true);
                opponent.canOpponentReadThoughts = true;

                Method getEntityMethod = null;
                try {
                    getEntityMethod = player.getClass().getDeclaredMethod("getGamePlayerEntity", World.class);
                    getEntityMethod.setAccessible(true);
                } catch (NoSuchMethodException e) {
                    return;
                }

                LivingEntity playerEntity, opponentEntity;
                try {
                    playerEntity = (LivingEntity) getEntityMethod.invoke(player, serverWorld);
                    opponentEntity = (LivingEntity) getEntityMethod.invoke(opponent, serverWorld);
                } catch (Exception e) {
                    return;
                }

                //game.makeAPick(opponentEntity, RockPaperScissorsGame.Pick.ROCK, true);
                //gameMixin.sendPick(serverWorld, opponent, false);
                if (opponentEntity instanceof ServerPlayerEntity) {
                    PacketManager.sendToClient(RPSGameStatePacket.mindRead(playerEntity.getId()), (ServerPlayerEntity) opponentEntity);
                }
                Field cheatedField;
                try {
                    cheatedField = player.getClass().getDeclaredField("hasCheatedBefore");
                    cheatedField.setAccessible(true);
                } catch (NoSuchFieldException e) {
                    return;
                }

                try {
                    if (!cheatedField.getBoolean(player)) {
                        world.playSound(null, playerEntity.getX(), playerEntity.getY(), playerEntity.getZ(),
                                SoundEvents.VILLAGER_WORK_LIBRARIAN.delegate.get(),
                                playerEntity.getSoundSource(), 1.0F, 1.0F);
                        cheatedField.setBoolean(player, true);
                    }
                } catch (IllegalAccessException ignored) {}
            });
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}